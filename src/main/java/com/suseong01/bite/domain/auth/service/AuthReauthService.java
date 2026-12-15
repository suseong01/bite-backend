package com.suseong01.bite.domain.auth.service;

import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.auth.dto.AuthReauthTokenResponse;
import com.suseong01.bite.domain.auth.exception.AuthErrorCode;
import com.suseong01.bite.domain.auth.mapper.AuthSocialAccountMapper;
import com.suseong01.bite.global.exception.BusinessException;

import lombok.RequiredArgsConstructor;

/**
 * 구글 재인증 결과(bite_reauth 쿠키)를 탈퇴용 재인증 토큰으로 바꾼다. FUNC-AUTH-011, API-AUTH-013
 * 로그인 회원은 Access Token 에서 온 memberId 로만 정하고, 쿠키의 구글 계정이 그 회원의 것인지 확인한다.
 * 조회만 하므로 트랜잭션을 걸지 않는다.
 */
@Service
@RequiredArgsConstructor
public class AuthReauthService {

	private static final String PROVIDER_GOOGLE = "GOOGLE";

	private final AuthReauthTokenProvider authReauthTokenProvider;
	private final AuthSocialAccountMapper authSocialAccountMapper;

	/**
	 * 쿠키 서명·만료·purpose 확인 → 쿠키의 구글 sub 로 연결된 회원 찾기 → 로그인 회원과 같은지 확인 → 토큰 발급.
	 * 하나라도 틀리면 REAUTH_REQUIRED.
	 */
	public AuthReauthTokenResponse issueWithdrawToken(Long memberId, String reauthCookie) {
		String googleSub = authReauthTokenProvider.parseCookieValue(reauthCookie);
		Long linkedMemberId = authSocialAccountMapper.findMemberIdByProviderUser(PROVIDER_GOOGLE, googleSub)
			.orElseThrow(() -> new BusinessException(AuthErrorCode.REAUTH_REQUIRED));
		if (!linkedMemberId.equals(memberId)) {
			throw new BusinessException(AuthErrorCode.REAUTH_REQUIRED);
		}
		return AuthReauthTokenResponse.builder()
			.reauthToken(authReauthTokenProvider.createWithdrawToken(memberId))
			.expiresIn(AuthReauthTokenProvider.VALIDITY.toSeconds())
			.build();
	}
}
