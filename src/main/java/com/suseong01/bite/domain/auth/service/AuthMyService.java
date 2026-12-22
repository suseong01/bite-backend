package com.suseong01.bite.domain.auth.service;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.suseong01.bite.domain.auth.dto.AuthMyCredentialRow;
import com.suseong01.bite.domain.auth.dto.AuthMyNicknameResponse;
import com.suseong01.bite.domain.auth.dto.AuthMyProfileResponse;
import com.suseong01.bite.domain.auth.dto.AuthMyProfileRow;
import com.suseong01.bite.domain.auth.exception.AuthErrorCode;
import com.suseong01.bite.domain.auth.mapper.AuthMyMapper;
import com.suseong01.bite.domain.auth.mapper.AuthRefreshTokenMapper;
import com.suseong01.bite.domain.common.facade.CommonStorageFacade;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalErrorCode;

import lombok.RequiredArgsConstructor;

/**
 * 내 정보 조회·수정·탈퇴. FUNC-AUTH-008 ~ FUNC-AUTH-011
 * 회원 식별은 항상 Access Token 의 memberId 로만 한다.
 */
@Service
@RequiredArgsConstructor
public class AuthMyService {

	private final AuthMyMapper authMyMapper;
	private final AuthRefreshTokenMapper authRefreshTokenMapper;
	private final PasswordEncoder passwordEncoder;
	private final AuthReauthTokenProvider authReauthTokenProvider;
	private final CommonStorageFacade storageFacade;

	/** FUNC-AUTH-008: 조회만 하므로 트랜잭션을 걸지 않는다. */
	public AuthMyProfileResponse getProfile(Long memberId) {
		AuthMyProfileRow row = authMyMapper.findProfileById(memberId)
			.orElseThrow(() -> new BusinessException(AuthErrorCode.MEMBER_NOT_FOUND));
		return AuthMyProfileResponse.builder()
			.memberId(row.getId())
			.email(row.getEmail())
			.nickname(row.getNickname())
			.profileImageUrl(toProfileImageUrl(row.getProfileImageKey()))
			.role(row.getRole())
			.hasPassword(row.isHasPassword())
			.hasGoogle(row.isHasGoogle())
			.reviewCount(row.getReviewCount())
			.followerCount(row.getFollowerCount())
			.followingCount(row.getFollowingCount())
			.build();
	}

	/**
	 * FUNC-AUTH-009: 닉네임 변경. 문장 몇 개뿐이라 트랜잭션을 걸지 않는다.
	 * 같은 닉네임이면 바꾸지 않고 성공으로 돌려준다.
	 */
	public AuthMyNicknameResponse changeNickname(Long memberId, String nickname) {
		String current = authMyMapper.findNicknameById(memberId)
			.orElseThrow(() -> new BusinessException(AuthErrorCode.MEMBER_NOT_FOUND));
		if (current.equals(nickname)) {
			return AuthMyNicknameResponse.builder().memberId(memberId).nickname(current).build();
		}
		if (authMyMapper.existsNicknameOfOthers(nickname, memberId)) {
			throw new BusinessException(AuthErrorCode.NICKNAME_DUPLICATE);
		}
		try {
			if (authMyMapper.updateNickname(memberId, nickname) == 0) {
				throw new BusinessException(AuthErrorCode.MEMBER_NOT_FOUND);
			}
		} catch (DuplicateKeyException e) {
			// 위 검사를 통과한 뒤 다른 사람이 먼저 같은 닉네임을 저장한 경우: UNIQUE 위반을 중복 코드로 바꾼다.
			throw new BusinessException(AuthErrorCode.NICKNAME_DUPLICATE);
		}
		return AuthMyNicknameResponse.builder().memberId(memberId).nickname(nickname).build();
	}

	/**
	 * FUNC-AUTH-009, FUNC-AUTH-010: 비밀번호가 있으면 변경, 없으면(구글 가입) 최초 설정.
	 * 비밀번호 저장과 Refresh 전체 폐기는 한 트랜잭션이다. 둘 중 하나만 되면 안 된다.
	 */
	@Transactional
	public void changePassword(Long memberId, String currentPassword, String newPassword) {
		AuthMyCredentialRow credential = authMyMapper.findCredentialById(memberId)
			.orElseThrow(() -> new BusinessException(AuthErrorCode.MEMBER_NOT_FOUND));
		String oldHash = credential.getPasswordHash();

		if (oldHash != null) {
			// 변경: 현재 비밀번호가 필수이고 맞아야 한다. (비밀번호가 없는 회원이 보낸 currentPassword 는 무시한다)
			if (currentPassword == null || currentPassword.isBlank()) {
				throw new BusinessException(GlobalErrorCode.INVALID_INPUT);
			}
			if (!passwordEncoder.matches(currentPassword, oldHash)) {
				throw new BusinessException(AuthErrorCode.LOGIN_FAILED);
			}
			if (passwordEncoder.matches(newPassword, oldHash)) {
				throw new BusinessException(GlobalErrorCode.INVALID_INPUT);
			}
		}

		String newHash = passwordEncoder.encode(newPassword);
		if (authMyMapper.updatePasswordHash(memberId, oldHash, newHash) == 0) {
			// 읽은 뒤에 다른 요청이 먼저 바꿨다. 다시 시도하면 바뀐 상태 기준으로 처리된다.
			throw new BusinessException(GlobalErrorCode.INVALID_INPUT);
		}
		// 이 요청에는 Refresh 쿠키가 안 실려 기기를 구분할 수 없으므로 이 회원의 모든 기기를 폐기한다.
		authRefreshTokenMapper.revokeAllByMemberId(memberId, LocalDateTime.now());
	}

	/**
	 * FUNC-AUTH-011: 본인 확인 후 탈퇴시킨다. member 익명화와 구글 연결·Refresh 삭제는 한 트랜잭션이다.
	 * 본인 확인은 구글 재인증 토큰(reauthToken) 또는 비밀번호이고, 둘 다 오면 reauthToken 을 먼저 검증한다.
	 * 비밀번호가 있는 회원도 유효한 reauthToken 이면 탈퇴할 수 있다.
	 * FUNC-AUTH-013: 프로필 사진 객체는 커밋된 뒤에 지운다.
	 */
	@Transactional
	public void withdraw(Long memberId, String password, String reauthToken) {
		boolean hasToken = reauthToken != null && !reauthToken.isBlank();
		boolean hasPassword = password != null && !password.isBlank();
		if (!hasToken && !hasPassword) {
			throw new BusinessException(GlobalErrorCode.INVALID_INPUT);
		}

		AuthMyCredentialRow credential = authMyMapper.findCredentialById(memberId)
			.orElseThrow(() -> new BusinessException(AuthErrorCode.MEMBER_NOT_FOUND));
		if (hasToken) {
			// 토큰의 회원이 로그인 회원과 같아야 한다. 서명·만료·purpose 는 provider 가 확인한다.
			if (!memberId.equals(authReauthTokenProvider.parseWithdrawToken(reauthToken))) {
				throw new BusinessException(AuthErrorCode.REAUTH_REQUIRED);
			}
		} else {
			// 비밀번호가 없는(구글 가입) 회원이 비밀번호만 보낸 경우
			if (credential.getPasswordHash() == null) {
				throw new BusinessException(GlobalErrorCode.INVALID_INPUT);
			}
			if (!passwordEncoder.matches(password, credential.getPasswordHash())) {
				throw new BusinessException(AuthErrorCode.LOGIN_FAILED);
			}
		}

		String profileImageKey = authMyMapper.findProfileImageKeyForUpdate(memberId).orElse(null);
		if (authMyMapper.withdrawMember(memberId) == 0) {
			throw new BusinessException(AuthErrorCode.MEMBER_NOT_FOUND);
		}
		authMyMapper.deleteSocialAccountsByMemberId(memberId);
		authMyMapper.deleteRefreshTokensByMemberId(memberId);
		if (profileImageKey != null) {
			deleteAfterCommit(profileImageKey);
		}
	}

	/** 롤백되면 DB 가 계속 이 키를 가리키므로, 커밋에 성공했을 때만 지운다. */
	private void deleteAfterCommit(String key) {
		TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
			@Override
			public void afterCommit() {
				storageFacade.deleteQuietly(List.of(key));
			}
		});
	}

	/** 사진이 없으면 null. */
	private String toProfileImageUrl(String profileImageKey) {
		return profileImageKey == null ? null : storageFacade.toUrl(profileImageKey);
	}
}
