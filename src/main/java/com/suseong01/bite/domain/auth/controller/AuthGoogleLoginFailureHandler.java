package com.suseong01.bite.domain.auth.controller;

import java.io.IOException;

import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.stereotype.Component;

import com.suseong01.bite.domain.auth.exception.AuthErrorCode;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * 구글 인증 단계에서 실패했을 때(취소, state 오류, 구글 통신 실패) 로그인 화면으로 302 이동시킨다.
 * FUNC-AUTH-006, API-AUTH-008
 * 구글 원문 오류 설명·인가 코드는 URL 과 로그에 남기지 않고, 스프링이 정한 짧은 오류 코드만 본다.
 * 재인증(FUNC-AUTH-011, API-AUTH-012)이었다면 /oauth/reauth-callback?errorCode= 로 보낸다.
 */
@Slf4j
@Component("googleLoginFailureHandler")
@RequiredArgsConstructor
public class AuthGoogleLoginFailureHandler implements AuthenticationFailureHandler {

	// 스프링 시큐리티가 OAuth2 인증 실패에 붙이는 오류 코드
	private static final String ERROR_ACCESS_DENIED = "access_denied";
	private static final String ERROR_AUTHORIZATION_REQUEST_NOT_FOUND = "authorization_request_not_found";
	private static final String ERROR_INVALID_STATE_PARAMETER = "invalid_state_parameter";
	private static final String ERROR_INVALID_REQUEST = "invalid_request";

	private final AuthGoogleRedirectUrls redirectUrls;

	@Override
	public void onAuthenticationFailure(HttpServletRequest request, HttpServletResponse response,
		AuthenticationException exception) throws IOException {
		AuthErrorCode errorCode = toErrorCode(exception);
		log.warn("[GOOGLE_LOGIN] failed code={}", errorCode.getCode());
		String redirectUrl = AuthGoogleAuthorizationRequestRepository.isReauth(request) ?
			redirectUrls.reauthError(errorCode.getCode()) : redirectUrls.loginError(errorCode.getCode());
		response.sendRedirect(redirectUrl);
	}

	private AuthErrorCode toErrorCode(AuthenticationException exception) {
		if (!(exception instanceof OAuth2AuthenticationException oauthException)) {
			return AuthErrorCode.GOOGLE_AUTH_FAILED;
		}
		return switch (oauthException.getError().getErrorCode()) {
			// 사용자가 구글 화면에서 취소·거절
			case ERROR_ACCESS_DENIED -> AuthErrorCode.GOOGLE_AUTH_DENIED;
			// state 가 없거나(요청 값 부족), 맞지 않거나, 저장된 요청이 없음(만료)
			case ERROR_AUTHORIZATION_REQUEST_NOT_FOUND, ERROR_INVALID_STATE_PARAMETER, ERROR_INVALID_REQUEST ->
				AuthErrorCode.INVALID_OAUTH_STATE;
			// 토큰 교환·사용자 정보 조회 실패 등
			default -> AuthErrorCode.GOOGLE_AUTH_FAILED;
		};
	}
}
