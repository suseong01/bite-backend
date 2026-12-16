package com.suseong01.bite.domain.auth.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import com.suseong01.bite.domain.auth.service.AuthReauthTokenProvider;

/**
 * 구글 재인증 결과 쿠키(bite_reauth)를 만들고 지운다. FUNC-AUTH-011, API-AUTH-012, API-AUTH-013
 * Path 를 /api/auth 로 둬서 토큰 교환 요청에만 실리게 한다. 유효 시간은 5분이다.
 */
@Component
public class AuthReauthCookieFactory {

	public static final String COOKIE_NAME = "bite_reauth";

	private static final String COOKIE_PATH = "/api/auth";
	private static final String SAME_SITE = "Lax";

	private final boolean secure;

	/** secure 는 Refresh 쿠키와 같은 설정(bite-backend.auth.cookie-secure, 기본 true)을 따른다. */
	public AuthReauthCookieFactory(@Value("${bite-backend.auth.cookie-secure:true}") boolean secure) {
		this.secure = secure;
	}

	/** 구글 재인증이 끝났을 때 심는 쿠키. */
	public ResponseCookie create(String cookieValue) {
		return ResponseCookie.from(COOKIE_NAME, cookieValue)
			.httpOnly(true)
			.secure(secure)
			.sameSite(SAME_SITE)
			.path(COOKIE_PATH)
			.maxAge(AuthReauthTokenProvider.VALIDITY)
			.build();
	}

	/** 토큰 교환 때 지운다. 이름·Path 가 같고 Max-Age=0 이어야 브라우저가 같은 쿠키로 보고 지운다. */
	public ResponseCookie delete() {
		return ResponseCookie.from(COOKIE_NAME, "")
			.httpOnly(true)
			.secure(secure)
			.sameSite(SAME_SITE)
			.path(COOKIE_PATH)
			.maxAge(0)
			.build();
	}
}
