package com.suseong01.bite.domain.auth.controller;

import static com.suseong01.bite.domain.auth.AuthTestFixtures.*;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.suseong01.bite.domain.common.facade.CommonStorageFacade;
import com.suseong01.bite.domain.auth.service.AuthTokenService;
import com.suseong01.bite.global.exception.GlobalExceptionHandler;
import com.suseong01.bite.global.security.JwtProperties;
import com.suseong01.bite.global.security.JwtTokenProvider;

import jakarta.servlet.http.Cookie;

/**
 * API-AUTH-004, API-AUTH-005, API-AUTH-006 의 경로, 응답 JSON, 쿠키 속성.
 * 보안 필터 없이 컨트롤러만 확인한다(경로 허용은 SecurityFilterChainTest 가 본다).
 */
class AuthTokenControllerTest {

	private static final String LOGIN_BODY = "{\"email\":\"bite@example.com\",\"password\":\"bite1234\"}";

	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);
		FakeAuthMemberMapper memberMapper = new FakeAuthMemberMapper();
		memberMapper.put(member(7L, "bite@example.com", passwordEncoder.encode("bite1234"), "ACTIVE"));
		JwtProperties jwtProperties = jwtProperties();
		AuthTokenService service = new AuthTokenService(memberMapper, new FakeAuthRefreshTokenMapper(), passwordEncoder,
			new JwtTokenProvider(jwtProperties), jwtProperties, memberId -> false,
			org.mockito.Mockito.mock(CommonStorageFacade.class));

		mockMvc = MockMvcBuilders.standaloneSetup(
				new AuthTokenController(service, new AuthRefreshCookieFactory(jwtProperties, true)))
			.setControllerAdvice(new GlobalExceptionHandler())
			.build();
	}

	private String loginAndGetSetCookie() throws Exception {
		return mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(LOGIN_BODY))
			.andExpect(status().isOk())
			.andReturn()
			.getResponse()
			.getHeader(HttpHeaders.SET_COOKIE);
	}

	private String valueOf(String setCookie) {
		return setCookie.substring("refreshToken=".length(), setCookie.indexOf(';'));
	}

	@Test
	@DisplayName("POST /api/auth/login: Access Token 은 본문으로, Refresh Token 은 HttpOnly 쿠키로만 준다")
	void loginReturnsAccessTokenInBodyAndRefreshInCookie() throws Exception {
		String setCookie = mockMvc.perform(
				post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(LOGIN_BODY))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.success").value(true))
			.andExpect(jsonPath("$.data.accessToken").isNotEmpty())
			.andExpect(jsonPath("$.data.expiresIn").value(1800))
			.andExpect(jsonPath("$.data.member.memberId").value(7))
			.andExpect(jsonPath("$.data.member.role").value("USER"))
			.andExpect(jsonPath("$.data.refreshToken").doesNotExist())
			.andReturn()
			.getResponse()
			.getHeader(HttpHeaders.SET_COOKIE);

		assertThat(setCookie).startsWith("refreshToken=")
			.contains("HttpOnly", "Secure", "SameSite=Lax", "Path=/api/auth", "Max-Age=1209600");
	}

	@Test
	@DisplayName("POST /api/auth/login: 비밀번호가 틀리면 401 LOGIN_FAILED, 쿠키는 내려가지 않는다")
	void loginWithWrongPasswordReturns401() throws Exception {
		var response = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
				.content("{\"email\":\"bite@example.com\",\"password\":\"wrong1234\"}"))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.success").value(false))
			.andExpect(jsonPath("$.code").value("LOGIN_FAILED"))
			.andReturn()
			.getResponse();

		assertThat(response.getHeader(HttpHeaders.SET_COOKIE)).isNull();
	}

	@Test
	@DisplayName("POST /api/auth/login: 이메일 형식 오류나 빈 비밀번호는 400 INVALID_INPUT")
	void loginWithInvalidInputReturns400() throws Exception {
		mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
				.content("{\"email\":\"not-an-email\",\"password\":\"bite1234\"}"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("INVALID_INPUT"));
		mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
				.content("{\"email\":\"bite@example.com\",\"password\":\"\"}"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("INVALID_INPUT"));
	}

	@Test
	@DisplayName("POST /api/auth/refresh: 쿠키로 새 Access Token 을 받고 새 Refresh 쿠키가 다시 내려온다")
	void refreshWithCookieReturnsNewTokens() throws Exception {
		String oldCookie = valueOf(loginAndGetSetCookie());

		String newSetCookie = mockMvc.perform(post("/api/auth/refresh").cookie(new Cookie("refreshToken", oldCookie)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.accessToken").isNotEmpty())
			.andExpect(jsonPath("$.data.member.memberId").value(7))
			.andReturn()
			.getResponse()
			.getHeader(HttpHeaders.SET_COOKIE);

		assertThat(newSetCookie).startsWith("refreshToken=").contains("Path=/api/auth", "Max-Age=1209600");
		assertThat(valueOf(newSetCookie)).isNotEqualTo(oldCookie);
	}

	@Test
	@DisplayName("POST /api/auth/refresh: 쿠키가 없으면 401 REFRESH_EXPIRED")
	void refreshWithoutCookieReturns401() throws Exception {
		mockMvc.perform(post("/api/auth/refresh"))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value("REFRESH_EXPIRED"));
	}

	@Test
	@DisplayName("POST /api/auth/logout: 쿠키가 없어도 성공하고 쿠키 삭제 헤더를 내려준다")
	void logoutWithoutCookieSucceedsAndClearsCookie() throws Exception {
		String setCookie = mockMvc.perform(post("/api/auth/logout"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.success").value(true))
			.andExpect(jsonPath("$.data").doesNotExist())
			.andReturn()
			.getResponse()
			.getHeader(HttpHeaders.SET_COOKIE);

		assertThat(setCookie).startsWith("refreshToken=;").contains("Path=/api/auth", "Max-Age=0");
	}

	@Test
	@DisplayName("POST /api/auth/logout 후에는 같은 쿠키로 재발급할 수 없다")
	void refreshAfterLogoutReturns401() throws Exception {
		String cookie = valueOf(loginAndGetSetCookie());

		mockMvc.perform(post("/api/auth/logout").cookie(new Cookie("refreshToken", cookie))).andExpect(status().isOk());

		mockMvc.perform(post("/api/auth/refresh").cookie(new Cookie("refreshToken", cookie)))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value("REFRESH_EXPIRED"));
	}
}
