package com.suseong01.bite.global.security;

import java.time.Duration;
import java.time.Instant;
import java.util.Base64;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/**
 * 테스트용 토큰 도우미. 운영 코드로는 만들 수 없는 "이미 만료된 토큰"을 만든다.
 */
final class JwtTestTokens {

	private JwtTestTokens() {
	}

	/** 서명은 올바르지만 1시간 전에 만료된 토큰 */
	static String expired(String base64Secret, Long memberId) {
		SecretKey key = new SecretKeySpec(Base64.getDecoder().decode(base64Secret), "HmacSHA256");
		JwtEncoder encoder = NimbusJwtEncoder.withSecretKey(key).build();
		Instant now = Instant.now();
		JwtClaimsSet claims = JwtClaimsSet.builder()
			.subject(String.valueOf(memberId))
			.issuedAt(now.minus(Duration.ofHours(2)))
			.expiresAt(now.minus(Duration.ofHours(1)))
			.build();
		JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
		return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
	}

}
