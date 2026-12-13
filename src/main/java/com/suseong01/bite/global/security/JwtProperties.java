package com.suseong01.bite.global.security;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * JWT 설정값. application.yml 의 bite.jwt.* 를 담는다.
 * FUNC-AUTH-003, FUNC-AUTH-012
 *
 * @param secret                 서명 비밀키 (Base64 문자열). 코드·로그에 남기지 않는다.
 * @param accessTokenValidity    Access Token 유효 시간 (30분)
 * @param refreshTokenValidity   Refresh Token 유효 시간 (14일)
 */
@Validated
@ConfigurationProperties(prefix = "bite-backend.jwt")
public record JwtProperties(@NotBlank String secret, @NotNull Duration accessTokenValidity,
							@NotNull Duration refreshTokenValidity) {

}
