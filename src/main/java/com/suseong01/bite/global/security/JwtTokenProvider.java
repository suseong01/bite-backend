package com.suseong01.bite.global.security;

import java.time.Duration;
import java.time.Instant;
import java.util.Base64;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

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

import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalErrorCode;

/**
 * Access Token(JWT) 발급과 검증. 토큰에는 회원 ID(sub)만 담고, 권한은 DB 기준이라 담지 않는다.
 * FUNC-AUTH-003, FUNC-AUTH-012
 */
@Component
public class JwtTokenProvider {

	/** HS256 은 256비트(32바이트) 이상의 키가 필요하다 */
	private static final int MIN_SECRET_BYTES = 32;

	private final JwtEncoder encoder;
	private final JwtDecoder decoder;
	private final Duration accessTokenValidity;

	public JwtTokenProvider(JwtProperties properties) {
		byte[] keyBytes = Base64.getDecoder().decode(properties.secret());
		if (keyBytes.length < MIN_SECRET_BYTES) {
			throw new IllegalStateException("bite.jwt.secret 은 Base64 디코딩 후 32바이트 이상이어야 합니다.");
		}
		SecretKey key = new SecretKeySpec(keyBytes, "HmacSHA256");

		this.encoder = NimbusJwtEncoder.withSecretKey(key).build();

		NimbusJwtDecoder nimbusDecoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
		// 기본 검증기는 만료와 위조를 같은 예외로 던져 구분할 수 없다. 서명 검증만 맡기고 만료는 직접 판단한다.
		nimbusDecoder.setJwtValidator(jwt -> OAuth2TokenValidatorResult.success());
		this.decoder = nimbusDecoder;

		this.accessTokenValidity = properties.accessTokenValidity();
	}

	/**
	 * 회원 ID로 Access Token 을 만든다.
	 */
	public String createAccessToken(Long memberId) {
		Instant now = Instant.now();
		JwtClaimsSet claims = JwtClaimsSet.builder()
			.subject(String.valueOf(memberId))
			.issuedAt(now)
			.expiresAt(now.plus(accessTokenValidity))
			.build();
		JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
		return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
	}

	/**
	 * 토큰을 검증하고 회원 ID 를 꺼낸다.
	 *
	 * @throws BusinessException 서명 오류·형식 오류는 UNAUTHORIZED, 만료는 TOKEN_EXPIRED
	 */
	public Long parseMemberId(String token) {
		Jwt jwt;
		try {
			jwt = decoder.decode(token);
		} catch (JwtException e) {
			throw new BusinessException(GlobalErrorCode.UNAUTHORIZED);
		}
		if (jwt.getExpiresAt() == null || !jwt.getExpiresAt().isAfter(Instant.now())) {
			throw new BusinessException(GlobalErrorCode.TOKEN_EXPIRED);
		}
		try {
			return Long.valueOf(jwt.getSubject());
		} catch (NumberFormatException e) {
			throw new BusinessException(GlobalErrorCode.UNAUTHORIZED);
		}
	}

}
