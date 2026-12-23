package com.suseong01.bite.domain.auth.controller;

import org.springframework.security.oauth2.client.web.AuthorizationRequestRepository;
import org.springframework.security.oauth2.client.web.HttpSessionOAuth2AuthorizationRequestRepository;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;
import org.springframework.stereotype.Component;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * 구글 인가 요청(state 포함)을 세션에 저장하고 꺼낸다. 저장·조회는 스프링 기본 저장소에 맡기고, 콜백에서 꺼낸 요청이
 * 재인증용(purpose=reauth)이면 그 사실을 이번 요청의 속성에 남겨 성공·실패 핸들러가 읽게 한다.
 * FUNC-AUTH-011, API-AUTH-012
 * 저장된 요청을 못 찾으면(state 위조·만료) 목적을 알 수 없어 일반 로그인 실패로 처리된다.
 */
@Component("googleAuthorizationRequestRepository")
public class AuthGoogleAuthorizationRequestRepository
	implements AuthorizationRequestRepository<OAuth2AuthorizationRequest> {

	private static final String REAUTH_REQUEST_ATTRIBUTE = "bite.reauth";

	private final AuthorizationRequestRepository<OAuth2AuthorizationRequest> delegate =
		new HttpSessionOAuth2AuthorizationRequestRepository();

	/** 이번 콜백 요청이 구글 재인증이면 true. */
	public static boolean isReauth(HttpServletRequest request) {
		return Boolean.TRUE.equals(request.getAttribute(REAUTH_REQUEST_ATTRIBUTE));
	}

	@Override
	public OAuth2AuthorizationRequest loadAuthorizationRequest(HttpServletRequest request) {
		return delegate.loadAuthorizationRequest(request);
	}

	@Override
	public void saveAuthorizationRequest(OAuth2AuthorizationRequest authorizationRequest, HttpServletRequest request,
		HttpServletResponse response) {
		delegate.saveAuthorizationRequest(authorizationRequest, request, response);
	}

	@Override
	public OAuth2AuthorizationRequest removeAuthorizationRequest(HttpServletRequest request,
		HttpServletResponse response) {
		OAuth2AuthorizationRequest authorizationRequest = delegate.removeAuthorizationRequest(request, response);
		if (authorizationRequest != null && AuthGoogleAuthorizationRequestResolver.PURPOSE_REAUTH.equals(
			authorizationRequest.getAttribute(AuthGoogleAuthorizationRequestResolver.PURPOSE_ATTRIBUTE))) {
			request.setAttribute(REAUTH_REQUEST_ATTRIBUTE, Boolean.TRUE);
		}
		return authorizationRequest;
	}
}
