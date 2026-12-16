package com.suseong01.bite.domain.auth.controller;

import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.DefaultOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;
import org.springframework.stereotype.Component;

import jakarta.servlet.http.HttpServletRequest;

/**
 * 구글 인증 화면으로 보내는 요청을 만든다. 쿼리가 purpose=reauth 이면 계정을 다시 고르게(prompt=login) 하고,
 * 이 요청이 재인증용이라는 표시를 인가 요청 속성에 남긴다. 다른 값이나 생략은 일반 로그인이다.
 * FUNC-AUTH-011, API-AUTH-012
 * 표시는 서버 세션에 저장된 인가 요청에 붙어 있으므로 state 와 함께 움직이고, 브라우저가 바꿀 수 없다.
 */
@Component("googleAuthorizationRequestResolver")
public class AuthGoogleAuthorizationRequestResolver implements OAuth2AuthorizationRequestResolver {

	/** 시작 요청의 쿼리 이름 */
	static final String PURPOSE_PARAM = "purpose";
	static final String PURPOSE_REAUTH = "reauth";
	/** 인가 요청 속성의 이름 */
	static final String PURPOSE_ATTRIBUTE = "bite.purpose";

	private final OAuth2AuthorizationRequestResolver delegate;

	public AuthGoogleAuthorizationRequestResolver(ClientRegistrationRepository clientRegistrationRepository) {
		this.delegate = new DefaultOAuth2AuthorizationRequestResolver(clientRegistrationRepository,
			"/oauth2/authorization");
	}

	@Override
	public OAuth2AuthorizationRequest resolve(HttpServletRequest request) {
		return customize(delegate.resolve(request), request);
	}

	@Override
	public OAuth2AuthorizationRequest resolve(HttpServletRequest request, String clientRegistrationId) {
		return customize(delegate.resolve(request, clientRegistrationId), request);
	}

	private OAuth2AuthorizationRequest customize(OAuth2AuthorizationRequest authorizationRequest,
		HttpServletRequest request) {
		if (authorizationRequest == null || !PURPOSE_REAUTH.equals(request.getParameter(PURPOSE_PARAM))) {
			return authorizationRequest;
		}
		return OAuth2AuthorizationRequest.from(authorizationRequest)
			.additionalParameters(parameters -> parameters.put("prompt", "login"))
			.attributes(attributes -> attributes.put(PURPOSE_ATTRIBUTE, PURPOSE_REAUTH))
			.build();
	}
}
