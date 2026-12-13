package com.suseong01.bite.global.security;

import static org.assertj.core.api.Assertions.*;

import java.time.Duration;

import org.junit.jupiter.api.Test;

import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalErrorCode;

class JwtTokenProviderTest {

	// 테스트 전용 더미 키(Base64). 실제 JWT_SECRET 이 아니다.
	private static final String SECRET = "dGVzdC1zZWNyZXQta2V5LWZvci1qd3QtdW5pdC10ZXN0LTAxMjM0NTY3ODk=";
	private static final String OTHER_SECRET = "YW5vdGhlci1zZWNyZXQta2V5LWZvci1qd3QtdW5pdC10ZXN0LWFiY2RlZmdoaQ==";

	private JwtTokenProvider provider(String secret, Duration accessValidity) {
		return new JwtTokenProvider(new JwtProperties(secret, accessValidity, Duration.ofDays(14)));
	}

	@Test
	void createdTokenReturnsSameMemberId() {
		JwtTokenProvider provider = provider(SECRET, Duration.ofMinutes(30));

		String token = provider.createAccessToken(7L);

		assertThat(provider.parseMemberId(token)).isEqualTo(7L);
	}

	@Test
	void expiredTokenThrowsTokenExpired() {
		JwtTokenProvider provider = provider(SECRET, Duration.ofMinutes(30));
		String token = JwtTestTokens.expired(SECRET, 7L);

		assertThatThrownBy(() -> provider.parseMemberId(token)).isInstanceOfSatisfying(BusinessException.class,
			e -> assertThat(e.getErrorCode()).isEqualTo(GlobalErrorCode.TOKEN_EXPIRED));
	}

	@Test
	void tokenSignedWithOtherKeyThrowsUnauthorized() {
		String token = provider(OTHER_SECRET, Duration.ofMinutes(30)).createAccessToken(7L);

		assertThatThrownBy(() -> provider(SECRET, Duration.ofMinutes(30)).parseMemberId(token)).isInstanceOfSatisfying(
			BusinessException.class, e -> assertThat(e.getErrorCode()).isEqualTo(GlobalErrorCode.UNAUTHORIZED));
	}

	@Test
	void brokenTokenThrowsUnauthorized() {
		JwtTokenProvider provider = provider(SECRET, Duration.ofMinutes(30));

		assertThatThrownBy(() -> provider.parseMemberId("not-a-jwt")).isInstanceOfSatisfying(BusinessException.class,
			e -> assertThat(e.getErrorCode()).isEqualTo(GlobalErrorCode.UNAUTHORIZED));
	}

	@Test
	void shortSecretIsRejected() {
		assertThatThrownBy(() -> provider("c2hvcnQ=", Duration.ofMinutes(30))).isInstanceOf(
			IllegalStateException.class);
	}

}
