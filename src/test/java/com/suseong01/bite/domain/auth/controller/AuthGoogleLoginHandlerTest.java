package com.suseong01.bite.domain.auth.controller;

import static com.suseong01.bite.domain.auth.AuthGoogleTestFixtures.*;
import static com.suseong01.bite.domain.auth.AuthTestFixtures.*;
import static org.assertj.core.api.Assertions.*;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import com.suseong01.bite.domain.common.facade.CommonStorageFacade;
import com.suseong01.bite.domain.auth.service.AuthGoogleAccountService;
import com.suseong01.bite.domain.auth.service.AuthGoogleLoginService;
import com.suseong01.bite.domain.auth.service.AuthReauthTokenProvider;
import com.suseong01.bite.domain.auth.service.AuthTokenService;
import com.suseong01.bite.global.security.JwtProperties;
import com.suseong01.bite.global.security.JwtTokenProvider;

/**
 * FUNC-AUTH-006 구글 로그인의 이동(302) 수용 기준: 성공은 Refresh 쿠키 + /oauth/callback, 실패는 /login?errorCode=.
 */
class AuthGoogleLoginHandlerTest {

	private static final String FRONT = "http://localhost:5173";

	private final AuthGoogleRedirectUrls redirectUrls = new AuthGoogleRedirectUrls(FRONT + "/");
	private final FakeAuthGoogleMemberMapper memberMapper = new FakeAuthGoogleMemberMapper();
	private final FakeAuthSocialAccountMapper socialMapper = new FakeAuthSocialAccountMapper();
	private final FakeAuthRefreshTokenMapper refreshMapper = new FakeAuthRefreshTokenMapper();
	private final Set<Long> sanctionedMembers = new HashSet<>();
	private final JwtProperties jwtProperties = jwtProperties();
	private final AuthGoogleLoginSuccessHandler successHandler = new AuthGoogleLoginSuccessHandler(
		new AuthGoogleLoginService(new AuthGoogleAccountService(memberMapper, socialMapper),
			new AuthTokenService(new FakeAuthMemberMapper(), refreshMapper, new BCryptPasswordEncoder(4),
				new JwtTokenProvider(jwtProperties), jwtProperties, sanctionedMembers::contains,
				org.mockito.Mockito.mock(CommonStorageFacade.class)),
			sanctionedMembers::contains),
		new AuthRefreshCookieFactory(jwtProperties, true), redirectUrls, new AuthReauthTokenProvider(jwtProperties),
		new AuthReauthCookieFactory(true));
	private final AuthGoogleLoginFailureHandler failureHandler = new AuthGoogleLoginFailureHandler(redirectUrls);

	private OAuth2AuthenticationToken googleLogin(String sub, String email, boolean verified, String name) {
		OidcIdToken idToken = new OidcIdToken("id-token-value", Instant.now(), Instant.now().plusSeconds(60),
			Map.of("sub", sub, "email", email, "email_verified", verified, "name", name));
		DefaultOidcUser user = new DefaultOidcUser(AuthorityUtils.createAuthorityList("OIDC_USER"), idToken);
		return new OAuth2AuthenticationToken(user, user.getAuthorities(), "google");
	}

	private MockHttpServletResponse success(OAuth2AuthenticationToken authentication) throws Exception {
		MockHttpServletResponse response = new MockHttpServletResponse();
		successHandler.onAuthenticationSuccess(new MockHttpServletRequest(), response, authentication);
		return response;
	}

	private String failureRedirect(OAuth2AuthenticationException exception) throws Exception {
		MockHttpServletResponse response = new MockHttpServletResponse();
		failureHandler.onAuthenticationFailure(new MockHttpServletRequest(), response, exception);
		return response.getRedirectedUrl();
	}

	/** 콜백에서 꺼낸 인가 요청이 재인증용이었다는 표시가 붙은 요청 */
	private MockHttpServletRequest reauthRequest() {
		AuthGoogleAuthorizationRequestRepository repository = new AuthGoogleAuthorizationRequestRepository();
		MockHttpServletRequest start = new MockHttpServletRequest();
		repository.saveAuthorizationRequest(OAuth2AuthorizationRequest.authorizationCode()
			.authorizationUri("https://accounts.google.com/o/oauth2/v2/auth")
			.clientId("client")
			.redirectUri("http://localhost/login/oauth2/code/google")
			.state("state-1")
			.attributes(a -> a.put(AuthGoogleAuthorizationRequestResolver.PURPOSE_ATTRIBUTE, "reauth"))
			.build(), start, new MockHttpServletResponse());
		MockHttpServletRequest callback = new MockHttpServletRequest();
		callback.setSession(start.getSession());
		callback.setParameter("state", "state-1");
		repository.removeAuthorizationRequest(callback, new MockHttpServletResponse());
		return callback;
	}

	@Test
	@DisplayName("AC-AUTH-006-03: 성공하면 Refresh 쿠키만 심고 /oauth/callback 으로 이동하며 URL 에 토큰·코드가 없다")
	void successRedirectsWithoutTokenInUrl() throws Exception {
		MockHttpServletResponse response = success(googleLogin("sub-1", "a@example.com", true, "구글이름"));

		assertThat(response.getRedirectedUrl()).isEqualTo(FRONT + "/oauth/callback");
		List<String> cookies = response.getHeaders(HttpHeaders.SET_COOKIE);
		assertThat(cookies).hasSize(1);
		assertThat(cookies.get(0)).startsWith("refreshToken=").contains("HttpOnly").contains("Path=/api/auth");
	}

	@Test
	@DisplayName("AC-AUTH-006-06: 제재 중이면 /login?errorCode=MEMBER_SANCTIONED 로 이동하고 쿠키가 없다")
	void sanctionedRedirectsToLoginWithoutCookie() throws Exception {
		memberMapper.put(member(7L, "a@example.com", "hash", "ACTIVE"));
		sanctionedMembers.add(7L);

		MockHttpServletResponse response = success(googleLogin("sub-1", "a@example.com", true, "구글이름"));

		assertThat(response.getRedirectedUrl()).isEqualTo(FRONT + "/login?errorCode=MEMBER_SANCTIONED");
		assertThat(response.getHeaders(HttpHeaders.SET_COOKIE)).isEmpty();
		assertThat(refreshMapper.rows).isEmpty();
	}

	@Test
	@DisplayName("이메일 미인증 계정 통합 시도는 /login?errorCode=GOOGLE_EMAIL_NOT_VERIFIED 로 이동한다")
	void unverifiedEmailRedirectsWithErrorCode() throws Exception {
		memberMapper.put(member(7L, "a@example.com", "hash", "ACTIVE"));

		MockHttpServletResponse response = success(googleLogin("sub-1", "a@example.com", false, "구글이름"));

		assertThat(response.getRedirectedUrl()).isEqualTo(FRONT + "/login?errorCode=GOOGLE_EMAIL_NOT_VERIFIED");
		assertThat(response.getHeaders(HttpHeaders.SET_COOKIE)).isEmpty();
	}

	@Test
	@DisplayName("구글 사용자 정보가 OIDC 가 아니면 GOOGLE_AUTH_FAILED 로 이동한다")
	void nonOidcPrincipalRedirectsToFailed() throws Exception {
		MockHttpServletResponse response = new MockHttpServletResponse();
		successHandler.onAuthenticationSuccess(new MockHttpServletRequest(), response,
			new TestingAuthenticationToken("user", "pw"));

		assertThat(response.getRedirectedUrl()).isEqualTo(FRONT + "/login?errorCode=GOOGLE_AUTH_FAILED");
	}

	@Test
	@DisplayName("AC-AUTH-006-04: 사용자가 취소하면 /login?errorCode=GOOGLE_AUTH_DENIED 로 돌아온다")
	void accessDeniedRedirectsToDenied() throws Exception {
		String url = failureRedirect(new OAuth2AuthenticationException(new OAuth2Error("access_denied")));

		assertThat(url).isEqualTo(FRONT + "/login?errorCode=GOOGLE_AUTH_DENIED");
	}

	@Test
	@DisplayName("AC-AUTH-006-05: state 가 없거나 맞지 않거나 저장된 요청이 없으면 INVALID_OAUTH_STATE 로 이동한다")
	void stateErrorsRedirectToInvalidState() throws Exception {
		for (String code : List.of("invalid_state_parameter", "authorization_request_not_found", "invalid_request")) {
			String url = failureRedirect(new OAuth2AuthenticationException(new OAuth2Error(code)));

			assertThat(url).as(code).isEqualTo(FRONT + "/login?errorCode=INVALID_OAUTH_STATE");
		}
	}

	@Test
	@DisplayName("구글 통신 실패 등 그 밖의 오류는 GOOGLE_AUTH_FAILED 로 이동하고 구글 원문 설명은 URL 에 없다")
	void otherErrorsRedirectToFailedWithoutRawMessage() throws Exception {
		String url = failureRedirect(new OAuth2AuthenticationException(
			new OAuth2Error("invalid_token_response", "secret-detail-from-google", null)));

		assertThat(url).isEqualTo(FRONT + "/login?errorCode=GOOGLE_AUTH_FAILED").doesNotContain("secret-detail");
	}

	@Test
	@DisplayName("재인증 성공: bite_reauth 쿠키만 심고 /oauth/reauth-callback 으로 이동하며, 회원·Refresh 는 만들지 않는다")
	void reauthSuccessSetsOnlyReauthCookie() throws Exception {
		MockHttpServletResponse response = new MockHttpServletResponse();

		successHandler.onAuthenticationSuccess(reauthRequest(), response,
			googleLogin("sub-1", "a@example.com", true, "구글이름"));

		assertThat(response.getRedirectedUrl()).isEqualTo(FRONT + "/oauth/reauth-callback");
		List<String> cookies = response.getHeaders(HttpHeaders.SET_COOKIE);
		assertThat(cookies).hasSize(1);
		assertThat(cookies.get(0)).startsWith("bite_reauth=")
			.contains("HttpOnly", "Path=/api/auth", "SameSite=Lax", "Max-Age=300")
			.doesNotContain("refreshToken");
		assertThat(memberMapper.all()).isEmpty();
		assertThat(socialMapper.links).isEmpty();
		assertThat(refreshMapper.rows).isEmpty();
	}

	@Test
	@DisplayName("재인증 실패(취소·통신 실패)는 쿠키 없이 /oauth/reauth-callback?errorCode= 로 이동한다")
	void reauthFailureRedirectsToReauthCallback() throws Exception {
		MockHttpServletResponse denied = new MockHttpServletResponse();
		failureHandler.onAuthenticationFailure(reauthRequest(), denied,
			new OAuth2AuthenticationException(new OAuth2Error("access_denied")));
		MockHttpServletResponse failed = new MockHttpServletResponse();
		failureHandler.onAuthenticationFailure(reauthRequest(), failed,
			new OAuth2AuthenticationException(new OAuth2Error("invalid_token_response")));

		assertThat(denied.getRedirectedUrl()).isEqualTo(FRONT + "/oauth/reauth-callback?errorCode=GOOGLE_AUTH_DENIED");
		assertThat(failed.getRedirectedUrl()).isEqualTo(FRONT + "/oauth/reauth-callback?errorCode=GOOGLE_AUTH_FAILED");
		assertThat(denied.getHeaders(HttpHeaders.SET_COOKIE)).isEmpty();
	}

	@Test
	@DisplayName("재인증으로 시작하지 않은 콜백 요청에는 재인증 표시가 없다")
	void requestWithoutReauthMarkIsNotReauth() throws Exception {
		assertThat(AuthGoogleAuthorizationRequestRepository.isReauth(new MockHttpServletRequest())).isFalse();
	}
}
