package com.suseong01.bite.domain.auth.controller;

import static com.suseong01.bite.domain.auth.AuthGoogleTestFixtures.*;
import static com.suseong01.bite.domain.auth.AuthTestFixtures.*;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.util.List;

import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.suseong01.bite.domain.auth.AuthGoogleTestFixtures.FakeAuthSocialAccountMapper.SavedLink;
import com.suseong01.bite.domain.auth.service.AuthReauthService;
import com.suseong01.bite.domain.auth.service.AuthReauthTokenProvider;
import com.suseong01.bite.global.exception.GlobalExceptionHandler;
import com.suseong01.bite.global.security.LoginMember;

/**
 * API-AUTH-013 의 경로, 응답 JSON, 성공·실패 모두 bite_reauth 쿠키를 지우는지 확인한다.
 * 보안 필터 없이 컨트롤러만 확인한다. 로그인 회원은 SecurityContext 에 직접 넣어 둔다.
 */
class AuthReauthControllerTest {

	private final AuthReauthTokenProvider provider = new AuthReauthTokenProvider(jwtProperties());
	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		FakeAuthSocialAccountMapper socialMapper = new FakeAuthSocialAccountMapper();
		socialMapper.links.add(new SavedLink(7L, "GOOGLE", "google-sub-1"));
		SecurityContextHolder.getContext()
			.setAuthentication(new UsernamePasswordAuthenticationToken(new LoginMember(7L, "USER"), null, List.of()));

		mockMvc = MockMvcBuilders.standaloneSetup(
				new AuthReauthController(new AuthReauthService(provider, socialMapper), new AuthReauthCookieFactory(true)))
			.setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
			.setControllerAdvice(new GlobalExceptionHandler())
			.build();
	}

	@AfterEach
	void tearDown() {
		SecurityContextHolder.clearContext();
	}

	@Test
	@DisplayName("POST /api/auth/reauth/token: 본인 구글 쿠키면 reauthToken 과 300 을 주고 쿠키를 지운다")
	void issueToken() throws Exception {
		var response = mockMvc.perform(post("/api/auth/reauth/token").cookie(
				new Cookie("bite_reauth", provider.createCookieValue("google-sub-1"))))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.success").value(true))
			.andExpect(jsonPath("$.data.reauthToken").isNotEmpty())
			.andExpect(jsonPath("$.data.expiresIn").value(300))
			.andReturn()
			.getResponse();

		assertThat(response.getHeader(HttpHeaders.SET_COOKIE)).startsWith("bite_reauth=")
			.contains("Max-Age=0", "Path=/api/auth", "HttpOnly");
	}

	@Test
	@DisplayName("POST /api/auth/reauth/token: 쿠키가 없으면 401 REAUTH_REQUIRED 이고 쿠키 삭제 헤더는 그래도 실린다")
	void missingCookieFailsButStillClearsCookie() throws Exception {
		var response = mockMvc.perform(post("/api/auth/reauth/token"))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value("REAUTH_REQUIRED"))
			.andReturn()
			.getResponse();

		assertThat(response.getHeader(HttpHeaders.SET_COOKIE)).startsWith("bite_reauth=").contains("Max-Age=0");
	}

	@Test
	@DisplayName("POST /api/auth/reauth/token: 다른 사람의 구글 계정이면 401 REAUTH_REQUIRED 이고 쿠키를 지운다")
	void otherGoogleAccountFailsAndClearsCookie() throws Exception {
		var response = mockMvc.perform(post("/api/auth/reauth/token").cookie(
				new Cookie("bite_reauth", provider.createCookieValue("someone-else"))))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value("REAUTH_REQUIRED"))
			.andReturn()
			.getResponse();

		assertThat(response.getHeader(HttpHeaders.SET_COOKIE)).contains("Max-Age=0");
	}
}
