package com.suseong01.bite.domain.auth.service;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;

import javax.crypto.Mac;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.stereotype.Component;

import com.suseong01.bite.domain.auth.exception.AuthErrorCode;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.security.JwtProperties;

/**
 * 구글 재인증에 쓰는 두 가지 짧은 토큰을 만들고 검사한다. FUNC-AUTH-011, API-AUTH-012, API-AUTH-013
 * - 재인증 쿠키(bite_reauth) 값: 구글 sub 를 담는다. purpose=REAUTH_COOKIE
 * - reauthToken: 탈퇴에만 쓰는 회원 ID 를 담는다. purpose=WITHDRAW
 * 서명 키는 JWT 비밀키에서 "bite-reauth-v1" 로 따로 파생한다. 그래서 Access Token 을 여기에 낼 수도, 여기서 만든 토큰을
 * Access Token 자리에 쓸 수도 없다. 두 토큰도 purpose 로 서로 구분한다. 토큰 원문은 로그에 남기지 않는다.
 * 어떤 검사에서 실패하든 REAUTH_REQUIRED 하나로 답한다.
 */
@Component
public class AuthReauthTokenProvider {

	public static final String PURPOSE_COOKIE = "REAUTH_COOKIE";
	public static final String PURPOSE_WITHDRAW = "WITHDRAW";
	/** 두 토큰의 유효 시간(5분) */
	public static final Duration VALIDITY = Duration.ofMinutes(5);

	private static final String KEY_LABEL = "bite-reauth-v1";
	private static final String PURPOSE_CLAIM = "purpose";

	private final JwtEncoder encoder;
	private final JwtDecoder decoder;
	private final Clock clock;

	@Autowired
	public AuthReauthTokenProvider(JwtProperties properties) {
		this(properties, Clock.systemUTC());
	}

	/** 시간을 바꿔 만료를 확인하는 테스트에서 쓴다. */
	AuthReauthTokenProvider(JwtProperties properties, Clock clock) {
		SecretKey key = deriveKey(Base64.getDecoder().decode(properties.secret()));
		this.encoder = NimbusJwtEncoder.withSecretKey(key).build();
		NimbusJwtDecoder nimbusDecoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
		// 서명 검증만 맡기고 만료·purpose 는 직접 판단한다.
		nimbusDecoder.setJwtValidator(jwt -> OAuth2TokenValidatorResult.success());
		this.decoder = nimbusDecoder;
		this.clock = clock;
	}

	/** 구글 재인증이 끝났을 때 bite_reauth 쿠키에 담을 값. */
	public String createCookieValue(String googleSub) {
		return create(googleSub, PURPOSE_COOKIE);
	}

	/** 쿠키 값을 검사하고 구글 sub 를 꺼낸다. */
	public String parseCookieValue(String cookieValue) {
		return decode(cookieValue, PURPOSE_COOKIE).getSubject();
	}

	/** 탈퇴에만 쓰는 재인증 토큰. */
	public String createWithdrawToken(Long memberId) {
		return create(String.valueOf(memberId), PURPOSE_WITHDRAW);
	}

	/** 재인증 토큰을 검사하고 회원 ID 를 꺼낸다. */
	public Long parseWithdrawToken(String token) {
		try {
			return Long.valueOf(decode(token, PURPOSE_WITHDRAW).getSubject());
		} catch (NumberFormatException e) {
			throw new BusinessException(AuthErrorCode.REAUTH_REQUIRED);
		}
	}

	private String create(String subject, String purpose) {
		Instant now = clock.instant();
		JwtClaimsSet claims = JwtClaimsSet.builder()
			.subject(subject)
			.claim(PURPOSE_CLAIM, purpose)
			.issuedAt(now)
			.expiresAt(now.plus(VALIDITY))
			.build();
		JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
		return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
	}

	private Jwt decode(String token, String expectedPurpose) {
		if (token == null || token.isBlank()) {
			throw new BusinessException(AuthErrorCode.REAUTH_REQUIRED);
		}
		Jwt jwt;
		try {
			jwt = decoder.decode(token);
		} catch (JwtException e) {
			throw new BusinessException(AuthErrorCode.REAUTH_REQUIRED);
		}
		boolean expired = jwt.getExpiresAt() == null || !jwt.getExpiresAt().isAfter(clock.instant());
		boolean wrongPurpose = !expectedPurpose.equals(jwt.getClaimAsString(PURPOSE_CLAIM));
		if (expired || wrongPurpose || jwt.getSubject() == null) {
			throw new BusinessException(AuthErrorCode.REAUTH_REQUIRED);
		}
		return jwt;
	}

	/** JWT 비밀키로 재인증 전용 키를 파생한다(HMAC-SHA256). */
	private SecretKey deriveKey(byte[] jwtSecret) {
		try {
			Mac mac = Mac.getInstance("HmacSHA256");
			mac.init(new SecretKeySpec(jwtSecret, "HmacSHA256"));
			return new SecretKeySpec(mac.doFinal(KEY_LABEL.getBytes(StandardCharsets.UTF_8)), "HmacSHA256");
		} catch (GeneralSecurityException e) {
			throw new IllegalStateException("재인증 서명 키를 만들 수 없습니다.", e);
		}
	}
}
