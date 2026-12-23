package com.suseong01.bite.domain.auth.controller;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.suseong01.bite.domain.auth.dto.AuthLoginRequest;
import com.suseong01.bite.domain.auth.dto.AuthTokenResponse;
import com.suseong01.bite.domain.auth.dto.AuthTokenResult;
import com.suseong01.bite.domain.auth.service.AuthTokenService;
import com.suseong01.bite.global.response.ApiResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 * 자체 로그인, 토큰 재발급, 로그아웃 API. API-AUTH-004, API-AUTH-005, API-AUTH-006 (모두 인증 헤더 불필요)
 */
@Tag(name = "Auth")
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthTokenController {

	private final AuthTokenService authTokenService;
	private final AuthRefreshCookieFactory refreshCookieFactory;

	/** API-AUTH-004 */
	@Operation(summary = "자체 로그인", description = "Access Token 은 응답 본문으로, Refresh Token 은 HttpOnly 쿠키(refreshToken)로 준다.")
	@SecurityRequirements
	@PostMapping("/login")
	public ResponseEntity<ApiResponse<AuthTokenResponse>> login(@Valid @RequestBody AuthLoginRequest request) {
		return withRefreshCookie(authTokenService.login(request));
	}

	/** API-AUTH-005 */
	@Operation(summary = "토큰 재발급", description = "Refresh 쿠키로 새 Access Token 을 주고, Refresh Token 도 새로 발급한다(회전).")
	@SecurityRequirements
	@PostMapping("/refresh")
	public ResponseEntity<ApiResponse<AuthTokenResponse>> refresh(
		@CookieValue(name = AuthRefreshCookieFactory.COOKIE_NAME, required = false) String refreshToken) {
		return withRefreshCookie(authTokenService.refresh(refreshToken));
	}

	/** API-AUTH-006 */
	@Operation(summary = "로그아웃", description = "이 기기의 Refresh Token 을 폐기하고 쿠키를 지운다. 쿠키가 없거나 이미 폐기돼도 성공한다.")
	@SecurityRequirements
	@PostMapping("/logout")
	public ResponseEntity<ApiResponse<Void>> logout(
		@CookieValue(name = AuthRefreshCookieFactory.COOKIE_NAME, required = false) String refreshToken) {
		authTokenService.logout(refreshToken);
		return ResponseEntity.ok()
			.header(HttpHeaders.SET_COOKIE, refreshCookieFactory.delete().toString())
			.body(ApiResponse.ok());
	}

	/** 본문에는 Access Token 만 담고, Refresh Token 원문은 Set-Cookie 로만 내려보낸다. */
	private ResponseEntity<ApiResponse<AuthTokenResponse>> withRefreshCookie(AuthTokenResult result) {
		return ResponseEntity.ok()
			.header(HttpHeaders.SET_COOKIE, refreshCookieFactory.create(result.refreshToken()).toString())
			.body(ApiResponse.ok(result.response()));
	}
}
