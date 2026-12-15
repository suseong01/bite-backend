package com.suseong01.bite.domain.auth.controller;

import java.io.IOException;

import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import com.suseong01.bite.domain.auth.dto.AuthGoogleProfile;
import com.suseong01.bite.domain.auth.exception.AuthErrorCode;
import com.suseong01.bite.domain.auth.service.AuthGoogleLoginService;
import com.suseong01.bite.global.exception.BusinessException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * 구글 인증이 성공한 뒤 우리 회원으로 로그인시킨다. FUNC-AUTH-006, FUNC-AUTH-007, API-AUTH-008
 * 성공하면 Refresh 쿠키를 심고 /oauth/callback 으로, 실패하면 /login?errorCode= 로 302 이동한다.
 * 토큰·인가 코드·구글 정보는 URL 과 로그에 남기지 않는다.
 */
@Slf4j
@Component("googleLoginSuccessHandler")
@RequiredArgsConstructor
public class AuthGoogleLoginSuccessHandler implements AuthenticationSuccessHandler {

	private final AuthGoogleLoginService authGoogleLoginService;
	private final AuthRefreshCookieFactory refreshCookieFactory;
	private final AuthGoogleRedirectUrls redirectUrls;

	@Override
	public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
		Authentication authentication) throws IOException {
		String redirectUrl;
		try {
			AuthGoogleProfile profile = toProfile(authentication);
			String refreshToken = authGoogleLoginService.login(profile);
			response.addHeader(HttpHeaders.SET_COOKIE, refreshCookieFactory.create(refreshToken).toString());
			redirectUrl = redirectUrls.loginSuccess();
		} catch (BusinessException e) {
			// 제재 중, 이메일 미인증 등 업무 규칙 실패. 코드 이름만 전달한다.
			redirectUrl = redirectUrls.loginError(e.getErrorCode().getCode());
		} catch (RuntimeException e) {
			// 예외 메시지에 구글 정보나 SQL 값이 들어 있을 수 있어 종류만 남긴다.
			log.warn("[GOOGLE_LOGIN] unexpected error type={}", e.getClass().getSimpleName());
			redirectUrl = redirectUrls.loginError(AuthErrorCode.GOOGLE_AUTH_FAILED.getCode());
		}
		response.sendRedirect(redirectUrl);
	}

	/** 스프링이 구글 ID 토큰에서 꺼내 준 사용자 정보를 우리 상자(AuthGoogleProfile)에 옮긴다. */
	private AuthGoogleProfile toProfile(Authentication authentication) {
		if (!(authentication.getPrincipal() instanceof OidcUser oidcUser)) {
			throw new BusinessException(AuthErrorCode.GOOGLE_AUTH_FAILED);
		}
		return new AuthGoogleProfile(oidcUser.getSubject(), oidcUser.getEmail(),
			Boolean.TRUE.equals(oidcUser.getEmailVerified()), oidcUser.getFullName());
	}
}
