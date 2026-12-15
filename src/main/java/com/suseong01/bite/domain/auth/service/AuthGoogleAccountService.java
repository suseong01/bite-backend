package com.suseong01.bite.domain.auth.service;

import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.suseong01.bite.domain.auth.dto.AuthGoogleProfile;
import com.suseong01.bite.domain.auth.dto.AuthMemberRow;
import com.suseong01.bite.domain.auth.exception.AuthErrorCode;
import com.suseong01.bite.domain.auth.mapper.AuthMemberMapper;
import com.suseong01.bite.domain.auth.mapper.AuthSocialAccountMapper;
import com.suseong01.bite.global.exception.BusinessException;

import lombok.RequiredArgsConstructor;

/**
 * 구글 계정으로 우리 회원을 정한다: 연결된 회원 → 같은 이메일 회원과 통합 → 새 회원 자동 가입.
 * FUNC-AUTH-006, FUNC-AUTH-007
 * 제재 확인과 토큰 발급은 이 클래스가 아니라 AuthGoogleLoginService 가 한다. 제재 중이어도 연결은 남아야 하기 때문이다.
 * 동시 요청으로 UNIQUE 위반(DuplicateKeyException)이 나면 이 트랜잭션은 취소되고, 호출하는 쪽이 다시 시도한다.
 */
@Service
@RequiredArgsConstructor
public class AuthGoogleAccountService {

	private static final String PROVIDER_GOOGLE = "GOOGLE";
	private static final String STATUS_ACTIVE = "ACTIVE";

	private static final int NICKNAME_MIN_LENGTH = 2;
	private static final int NICKNAME_MAX_LENGTH = 30;
	private static final int NICKNAME_SUFFIX_DIGITS = 4;
	private static final int NICKNAME_SUFFIX_BOUND = 10_000;
	private static final int NICKNAME_RETRY_LIMIT = 10;
	/** 구글 이름이 비었거나 2자 미만일 때 쓰는 기본 닉네임 */
	private static final String DEFAULT_NICKNAME = "bite";
	/** 탈퇴 익명 닉네임(탈퇴회원_{id})과 겹치지 않도록 자체 가입처럼 이 접두사 이름은 쓰지 않는다. */
	private static final String WITHDRAWN_NICKNAME_PREFIX = "탈퇴회원_";

	private final AuthMemberMapper authMemberMapper;
	private final AuthSocialAccountMapper authSocialAccountMapper;

	/** 구글 프로필에 해당하는 ACTIVE 회원을 돌려준다. 필요하면 연결을 추가하거나 새 회원을 만든다. */
	@Transactional
	public AuthMemberRow findOrCreateMember(AuthGoogleProfile profile) {
		// 구글이 이 값을 안 주면 어느 회원인지 정할 수 없다.
		if (isBlank(profile.sub()) || isBlank(profile.email())) {
			throw new BusinessException(AuthErrorCode.GOOGLE_AUTH_FAILED);
		}

		// 1) 이미 연결된 구글 계정이면 그 회원으로 로그인한다. (FUNC-AUTH-006)
		Optional<Long> linkedMemberId = authSocialAccountMapper.findMemberIdByProviderUser(PROVIDER_GOOGLE,
			profile.sub());
		if (linkedMemberId.isPresent()) {
			return authMemberMapper.findById(linkedMemberId.get())
				.filter(member -> STATUS_ACTIVE.equals(member.getStatus()))
				.orElseThrow(() -> new BusinessException(AuthErrorCode.GOOGLE_AUTH_FAILED));
		}

		// 2) 같은 이메일의 ACTIVE 회원이 있으면 구글 계정을 연결한다. (FUNC-AUTH-007)
		Optional<AuthMemberRow> sameEmailMember = authMemberMapper.findByEmail(profile.email())
			.filter(member -> STATUS_ACTIVE.equals(member.getStatus()));
		if (sameEmailMember.isPresent()) {
			return linkToExistingMember(sameEmailMember.get(), profile);
		}

		// 3) 둘 다 없으면 새 회원을 만든다. (FUNC-AUTH-006)
		// 이 경로는 email_verified 를 확인하지 않는다. 명세가 정하지 않은 경계이고, 지금은 허용하기로 했다.
		return signUp(profile);
	}

	/** 계정 통합: 이메일이 인증됐고, 그 회원에 아직 구글 계정이 없을 때만 연결한다. 회원 정보는 바꾸지 않는다. */
	private AuthMemberRow linkToExistingMember(AuthMemberRow member, AuthGoogleProfile profile) {
		if (!profile.emailVerified()) {
			throw new BusinessException(AuthErrorCode.GOOGLE_EMAIL_NOT_VERIFIED);
		}
		if (authSocialAccountMapper.existsByMemberIdAndProvider(member.getId(), PROVIDER_GOOGLE)) {
			throw new BusinessException(AuthErrorCode.GOOGLE_AUTH_FAILED);
		}
		authSocialAccountMapper.insertSocialAccount(member.getId(), PROVIDER_GOOGLE, profile.sub());
		return member;
	}

	/** 자동 가입: 비밀번호 없는 회원과 구글 연결을 같은 트랜잭션으로 저장한다. 구글 프로필 사진은 가져오지 않는다. */
	private AuthMemberRow signUp(AuthGoogleProfile profile) {
		AuthMemberRow member = AuthMemberRow.builder()
			.email(profile.email())
			.passwordHash(null)
			.nickname(generateNickname(profile.name()))
			.build();
		authMemberMapper.insertMember(member);
		authSocialAccountMapper.insertSocialAccount(member.getId(), PROVIDER_GOOGLE, profile.sub());
		return member;
	}

	/**
	 * 닉네임 자동 생성: 구글 이름을 2~30자로 맞추고, 겹치면 뒤에 숫자 4자리를 붙여 다시 만든다.
	 * 이름이 비었거나 2자 미만이면 "bite" 를 쓴다(명세에 없는 경계라 구현 시 정한 값).
	 */
	private String generateNickname(String name) {
		String base = isBlank(name) ? "" : name.trim();
		if (base.length() < NICKNAME_MIN_LENGTH || base.startsWith(WITHDRAWN_NICKNAME_PREFIX)) {
			base = DEFAULT_NICKNAME;
		}
		base = truncate(base, NICKNAME_MAX_LENGTH);
		if (!authMemberMapper.existsByNickname(base)) {
			return base;
		}

		// 숫자를 붙여도 30자를 넘지 않게 이름을 먼저 줄인다.
		String shortened = truncate(base, NICKNAME_MAX_LENGTH - NICKNAME_SUFFIX_DIGITS);
		for (int i = 0; i < NICKNAME_RETRY_LIMIT; i++) {
			int number = ThreadLocalRandom.current().nextInt(NICKNAME_SUFFIX_BOUND);
			String candidate = shortened + String.format("%0" + NICKNAME_SUFFIX_DIGITS + "d", number);
			if (!authMemberMapper.existsByNickname(candidate)) {
				return candidate;
			}
		}
		throw new BusinessException(AuthErrorCode.GOOGLE_AUTH_FAILED);
	}

	/** 최대 길이로 자른다. 이모지 같은 두 칸짜리 글자가 경계에 걸리면 깨지지 않게 그 글자는 뺀다. */
	private String truncate(String value, int maxLength) {
		if (value.length() <= maxLength) {
			return value;
		}
		int end = Character.isHighSurrogate(value.charAt(maxLength - 1)) ? maxLength - 1 : maxLength;
		return value.substring(0, end);
	}

	private boolean isBlank(String value) {
		return value == null || value.isBlank();
	}
}
