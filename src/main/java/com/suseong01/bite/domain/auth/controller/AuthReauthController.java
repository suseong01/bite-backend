package com.suseong01.bite.domain.auth.controller;

import org.springframework.http.HttpHeaders;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.suseong01.bite.domain.auth.dto.AuthReauthTokenResponse;
import com.suseong01.bite.domain.auth.service.AuthReauthService;
import com.suseong01.bite.global.response.ApiResponse;
import com.suseong01.bite.global.security.LoginMember;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;

/**
 * 구글 재인증 토큰 교환 API. API-AUTH-013, FUNC-AUTH-011
 * 재인증 시작(API-AUTH-012)과 콜백(API-AUTH-008)은 Spring Security 의 구글 로그인 경로가 맡는다.
 */
@Tag(name = "Auth")
@RestController
@RequestMapping("/api/auth/reauth")
@RequiredArgsConstructor
public class AuthReauthController {

	private final AuthReauthService authReauthService;
	private final AuthReauthCookieFactory reauthCookieFactory;

	/** API-AUTH-013 */
	@Operation(summary = "재인증 토큰 교환", description = "구글 재로그인 결과(bite_reauth 쿠키)가 로그인 회원 본인의 구글 계정이면 탈퇴에만 쓰는 5분짜리 재인증 토큰을 준다. 성공·실패와 관계없이 쿠키를 지운다.")
	@PostMapping("/token")
	public ApiResponse<AuthReauthTokenResponse> issueToken(@AuthenticationPrincipal LoginMember loginMember,
		@CookieValue(name = AuthReauthCookieFactory.COOKIE_NAME, required = false) String reauthCookie,
		HttpServletResponse response) {
		// 실패해도 지워야 하므로 서비스를 부르기 전에 삭제 헤더를 싣는다. 다시 시도하려면 구글 재인증부터 한다.
		response.addHeader(HttpHeaders.SET_COOKIE, reauthCookieFactory.delete().toString());
		return ApiResponse.ok(authReauthService.issueWithdrawToken(loginMember.memberId(), reauthCookie));
	}
}
