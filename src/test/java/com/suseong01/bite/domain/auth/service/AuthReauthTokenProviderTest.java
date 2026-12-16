package com.suseong01.bite.domain.auth.service;

import static com.suseong01.bite.domain.auth.AuthTestFixtures.*;
import static org.assertj.core.api.Assertions.*;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.suseong01.bite.domain.auth.exception.AuthErrorCode;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.security.JwtTokenProvider;

/**
 * FUNC-AUTH-011 재인증 쿠키 값과 탈퇴용 재인증 토큰의 서명·만료·purpose 확인.
 */
class AuthReauthTokenProviderTest {

	private final AuthReauthTokenProvider provider = new AuthReauthTokenProvider(jwtProperties());

	private void assertReauthRequired(Runnable call) {
		assertThatThrownBy(call::run).isInstanceOf(BusinessException.class)
			.satisfies(e -> assertThat(((BusinessException)e).getErrorCode()).isEqualTo(AuthErrorCode.REAUTH_REQUIRED));
	}

	@Test
	@DisplayName("쿠키 값에 담은 구글 sub 를 그대로 꺼낼 수 있다")
	void cookieValueRoundTrip() {
		assertThat(provider.parseCookieValue(provider.createCookieValue("google-sub-1"))).isEqualTo("google-sub-1");
	}

	@Test
	@DisplayName("재인증 토큰에 담은 회원 ID 를 그대로 꺼낼 수 있다")
	void withdrawTokenRoundTrip() {
		assertThat(provider.parseWithdrawToken(provider.createWithdrawToken(42L))).isEqualTo(42L);
	}

	@Test
	@DisplayName("쿠키 값과 재인증 토큰은 purpose 가 달라 서로 대신 쓸 수 없다")
	void purposesAreSeparate() {
		assertReauthRequired(() -> provider.parseWithdrawToken(provider.createCookieValue("7")));
		assertReauthRequired(() -> provider.parseCookieValue(provider.createWithdrawToken(7L)));
	}

	@Test
	@DisplayName("Access Token 은 재인증 토큰으로 쓸 수 없다(서명 키가 다르다)")
	void accessTokenIsNotAccepted() {
		String accessToken = new JwtTokenProvider(jwtProperties()).createAccessToken(7L);

		assertReauthRequired(() -> provider.parseWithdrawToken(accessToken));
		assertReauthRequired(() -> provider.parseCookieValue(accessToken));
	}

	@Test
	@DisplayName("5분이 지난 토큰은 거절한다")
	void expiredTokenIsRejected() {
		Clock tenMinutesAgo = Clock.fixed(Instant.now().minusSeconds(600), ZoneOffset.UTC);
		AuthReauthTokenProvider old = new AuthReauthTokenProvider(jwtProperties(), tenMinutesAgo);

		assertReauthRequired(() -> provider.parseWithdrawToken(old.createWithdrawToken(7L)));
		assertReauthRequired(() -> provider.parseCookieValue(old.createCookieValue("sub")));
	}

	@Test
	@DisplayName("위조·형식 오류·빈 값은 모두 REAUTH_REQUIRED")
	void brokenValuesAreRejected() {
		String valid = provider.createWithdrawToken(7L);
		String tampered = valid.substring(0, valid.length() - 2) + (valid.endsWith("AA") ? "BB" : "AA");

		assertReauthRequired(() -> provider.parseWithdrawToken(tampered));
		assertReauthRequired(() -> provider.parseWithdrawToken("not-a-jwt"));
		assertReauthRequired(() -> provider.parseWithdrawToken(null));
		assertReauthRequired(() -> provider.parseCookieValue(" "));
	}
}
