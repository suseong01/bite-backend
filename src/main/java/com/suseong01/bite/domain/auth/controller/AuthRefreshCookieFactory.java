package com.suseong01.bite.domain.auth.controller;

import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import com.suseong01.bite.global.security.JwtProperties;

/**
 * Refresh Token 쿠키를 만들고 지운다. 속성을 한 곳에서 정해 로그인·재발급·로그아웃이 같게 쓴다.
 * FUNC-AUTH-003, FUNC-AUTH-004, FUNC-AUTH-005
 */
@Component
public class AuthRefreshCookieFactory {

	public static final String COOKIE_NAME = "refreshToken";

	/** 이 경로의 요청에만 쿠키가 실려, 다른 API 요청에는 Refresh 가 따라가지 않는다 */
	private static final String COOKIE_PATH = "/api/auth";
	private static final String SAME_SITE = "Lax";

	private final JwtProperties jwtProperties;
	private final boolean secure;

	/**
	 * secure 는 기본 true 이다. http 로컬 개발에서 쿠키가 저장되지 않을 때만 .env 에
	 * bite-backend.auth.cookie-secure=false 를 넣어 끈다.
	 */
	public AuthRefreshCookieFactory(JwtProperties jwtProperties,
		@Value("${bite-backend.auth.cookie-secure:true}") boolean secure) {
		this.jwtProperties = jwtProperties;
		this.secure = secure;
	}

	/** 로그인·재발급 때 심는 쿠키. 유효 기간은 Refresh 유효 시간(14일)과 같다. */
	public ResponseCookie create(String refreshToken) {
		return ResponseCookie.from(COOKIE_NAME, refreshToken)
			.httpOnly(true)
			.secure(secure)
			.sameSite(SAME_SITE)
			.path(COOKIE_PATH)
			.maxAge(jwtProperties.refreshTokenValidity())
			.build();
	}

	/** 로그아웃 때 쿠키를 지운다. 이름·Path 가 같고 Max-Age=0 이어야 브라우저가 같은 쿠키로 보고 지운다. */
	public ResponseCookie delete() {
		return ResponseCookie.from(COOKIE_NAME, "")
			.httpOnly(true)
			.secure(secure)
			.sameSite(SAME_SITE)
			.path(COOKIE_PATH)
			.maxAge(Duration.ZERO)
			.build();
	}
}
