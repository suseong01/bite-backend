package com.suseong01.bite.domain.auth.controller;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 구글 로그인이 끝난 뒤 브라우저를 보낼 프론트 주소를 만든다. 프론트 주소는 설정(FRONTEND_BASE_URL)에서 읽는다.
 * FUNC-AUTH-006
 */
@Component
public class AuthGoogleRedirectUrls {

	private static final String LOGIN_SUCCESS_PATH = "/oauth/callback";
	private static final String LOGIN_ERROR_PATH = "/login";
	private static final String REAUTH_CALLBACK_PATH = "/oauth/reauth-callback";

	private final String frontendBaseUrl;

	public AuthGoogleRedirectUrls(@Value("${bite-backend.auth.frontend-base-url}") String frontendBaseUrl) {
		// 설정 끝에 / 가 있어도 // 가 되지 않게 지운다.
		this.frontendBaseUrl =
			frontendBaseUrl.endsWith("/") ? frontendBaseUrl.substring(0, frontendBaseUrl.length() - 1) :
				frontendBaseUrl;
	}

	/** 로그인 성공: 토큰은 URL 에 없고 Refresh 쿠키만 심겨 있다. 화면이 재발급을 불러 Access Token 을 받는다. */
	public String loginSuccess() {
		return frontendBaseUrl + LOGIN_SUCCESS_PATH;
	}

	/** 로그인 실패: 에러 코드만 쿼리로 전달한다. 구글 원문 오류·인가 코드는 싣지 않는다. */
	public String loginError(String errorCode) {
		return frontendBaseUrl + LOGIN_ERROR_PATH + "?errorCode=" + URLEncoder.encode(errorCode,
			StandardCharsets.UTF_8);
	}

	/** 재인증 성공(FUNC-AUTH-011): bite_reauth 쿠키만 심겨 있다. 화면이 토큰 교환(API-AUTH-013)을 부른다. */
	public String reauthSuccess() {
		return frontendBaseUrl + REAUTH_CALLBACK_PATH;
	}

	/** 재인증 실패: 쿠키 없이 에러 코드만 쿼리로 전달한다. */
	public String reauthError(String errorCode) {
		return frontendBaseUrl + REAUTH_CALLBACK_PATH + "?errorCode=" + URLEncoder.encode(errorCode,
			StandardCharsets.UTF_8);
	}
}
