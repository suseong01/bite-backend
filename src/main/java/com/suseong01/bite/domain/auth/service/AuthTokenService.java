package com.suseong01.bite.domain.auth.service;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.suseong01.bite.domain.auth.dto.AuthLoginRequest;
import com.suseong01.bite.domain.auth.dto.AuthMemberRow;
import com.suseong01.bite.domain.auth.dto.AuthMemberSummary;
import com.suseong01.bite.domain.auth.dto.AuthRefreshTokenRow;
import com.suseong01.bite.domain.auth.dto.AuthTokenResponse;
import com.suseong01.bite.domain.auth.dto.AuthTokenResult;
import com.suseong01.bite.domain.auth.exception.AuthErrorCode;
import com.suseong01.bite.domain.auth.mapper.AuthMemberMapper;
import com.suseong01.bite.domain.auth.mapper.AuthRefreshTokenMapper;
import com.suseong01.bite.domain.common.facade.CommonStorageFacade;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalErrorCode;
import com.suseong01.bite.global.security.JwtProperties;
import com.suseong01.bite.global.security.JwtTokenProvider;
import com.suseong01.bite.global.security.MemberSanctionChecker;
import com.suseong01.bite.global.util.HashUtils;

import lombok.RequiredArgsConstructor;

/**
 * 자체 로그인, 토큰 재발급(Refresh 회전), 로그아웃. FUNC-AUTH-003, FUNC-AUTH-004, FUNC-AUTH-005
 * 비밀번호·토큰 원문은 로그에 남기지 않는다.
 */
@Service
@RequiredArgsConstructor
public class AuthTokenService {

	private static final String STATUS_ACTIVE = "ACTIVE";
	private static final int REFRESH_TOKEN_BYTES = 32;

	private final AuthMemberMapper authMemberMapper;
	private final AuthRefreshTokenMapper authRefreshTokenMapper;
	private final PasswordEncoder passwordEncoder;
	private final JwtTokenProvider jwtTokenProvider;
	private final JwtProperties jwtProperties;
	private final MemberSanctionChecker memberSanctionChecker;
	private final CommonStorageFacade storageFacade;
	private final SecureRandom secureRandom = new SecureRandom();

	/**
	 * FUNC-AUTH-003: 이메일·비밀번호를 확인하고 Access Token 과 Refresh Token 을 발급한다.
	 * 저장은 마지막 INSERT 한 번이라 트랜잭션을 걸지 않는다.
	 */
	public AuthTokenResult login(AuthLoginRequest request) {
		// 없는 이메일, 탈퇴, 구글 전용, 비밀번호 불일치는 구분하지 않고 같은 에러를 준다.
		AuthMemberRow member = authMemberMapper.findByEmail(request.email())
			.filter(found -> canLogin(found, request.password()))
			.orElseThrow(() -> new BusinessException(AuthErrorCode.LOGIN_FAILED));

		// 제재 여부는 비밀번호가 맞은 뒤에만 알려 준다. 제재 중이면 토큰도 Refresh 행도 만들지 않는다.
		if (memberSanctionChecker.isSanctioned(member.getId())) {
			throw new BusinessException(GlobalErrorCode.MEMBER_SANCTIONED);
		}

		return issueTokens(member, LocalDateTime.now());
	}

	/**
	 * FUNC-AUTH-004: Refresh Token 으로 새 Access Token 을 주고 Refresh Token 도 새로 바꾼다(회전).
	 * 폐기한 뒤 예외를 던지는 경로(탈취 의심, 제재)가 있어, BusinessException 에서는 롤백하지 않는다.
	 * 롤백하면 방금 한 폐기까지 취소되기 때문이다.
	 */
	@Transactional(noRollbackFor = BusinessException.class)
	public AuthTokenResult refresh(String refreshToken) {
		if (refreshToken == null || refreshToken.isBlank()) {
			throw new BusinessException(AuthErrorCode.REFRESH_EXPIRED);
		}

		LocalDateTime now = LocalDateTime.now();
		AuthRefreshTokenRow saved = authRefreshTokenMapper.findByTokenHash(HashUtils.sha256(refreshToken))
			.orElseThrow(() -> new BusinessException(AuthErrorCode.REFRESH_EXPIRED));

		// 이미 폐기된 Refresh 가 다시 왔다 = 탈취 의심. 그 회원의 유효한 Refresh 를 모두 폐기한다.
		if (saved.getRevokedAt() != null) {
			authRefreshTokenMapper.revokeAllByMemberId(saved.getMemberId(), now);
			throw new BusinessException(AuthErrorCode.REFRESH_EXPIRED);
		}
		if (!saved.getExpiresAt().isAfter(now)) {
			throw new BusinessException(AuthErrorCode.REFRESH_EXPIRED);
		}

		AuthMemberRow member = authMemberMapper.findById(saved.getMemberId())
			.filter(found -> STATUS_ACTIVE.equals(found.getStatus()))
			.orElseThrow(() -> new BusinessException(AuthErrorCode.REFRESH_EXPIRED));

		// 제재 중이면 사용한 Refresh 만 폐기하고 새로 발급하지 않는다.
		if (memberSanctionChecker.isSanctioned(member.getId())) {
			authRefreshTokenMapper.revokeById(saved.getId(), now);
			throw new BusinessException(GlobalErrorCode.MEMBER_SANCTIONED);
		}

		// 바뀐 행이 0이면 같은 Refresh 로 동시에 온 다른 요청이 먼저 폐기한 것이다. 먼저 폐기한 요청만 성공한다.
		if (authRefreshTokenMapper.revokeById(saved.getId(), now) == 0) {
			throw new BusinessException(AuthErrorCode.REFRESH_EXPIRED);
		}

		return issueTokens(member, now);
	}

	/**
	 * FUNC-AUTH-005: 이 기기의 Refresh 만 폐기한다. 쿠키가 없거나 이미 폐기돼도 에러 없이 끝난다.
	 */
	public void logout(String refreshToken) {
		if (refreshToken == null || refreshToken.isBlank()) {
			return;
		}
		authRefreshTokenMapper.revokeByTokenHash(HashUtils.sha256(refreshToken), LocalDateTime.now());
	}

	/** 로그인 가능한 회원인가: ACTIVE 이고, 비밀번호가 있고(구글 전용 제외), 비밀번호가 맞는다. */
	private boolean canLogin(AuthMemberRow member, String rawPassword) {
		return STATUS_ACTIVE.equals(member.getStatus()) && member.getPasswordHash() != null && passwordEncoder.matches(
			rawPassword, member.getPasswordHash());
	}

	/** Access Token 을 만들고 새 Refresh 의 해시를 저장한다. 로그인·재발급·구글 로그인(FUNC-AUTH-006)이 같이 쓴다. */
	public AuthTokenResult issueTokens(AuthMemberRow member, LocalDateTime now) {
		String accessToken = jwtTokenProvider.createAccessToken(member.getId());

		String refreshToken = generateRefreshToken();
		authRefreshTokenMapper.insertRefreshToken(member.getId(), HashUtils.sha256(refreshToken),
			now.plus(jwtProperties.refreshTokenValidity()));

		AuthMemberSummary summary = AuthMemberSummary.builder()
			.memberId(member.getId())
			.nickname(member.getNickname())
			.profileImageUrl(toProfileImageUrl(member.getProfileImageKey()))
			.role(member.getRole())
			.build();
		AuthTokenResponse response = AuthTokenResponse.builder()
			.accessToken(accessToken)
			.expiresIn(jwtProperties.accessTokenValidity().toSeconds())
			.member(summary)
			.build();
		return new AuthTokenResult(response, refreshToken);
	}

	/** 추측할 수 없는 값: SecureRandom 32바이트를 URL 에 쓸 수 있는 Base64 문자열로 바꾼다. */
	private String generateRefreshToken() {
		byte[] bytes = new byte[REFRESH_TOKEN_BYTES];
		secureRandom.nextBytes(bytes);
		return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
	}

	/** 사진이 없으면 null. */
	private String toProfileImageUrl(String profileImageKey) {
		return profileImageKey == null ? null : storageFacade.toUrl(profileImageKey);
	}
}
