package com.suseong01.bite.domain.auth.controller;

import static com.suseong01.bite.domain.auth.AuthMyTestFixtures.*;
import static com.suseong01.bite.domain.auth.AuthTestFixtures.*;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.suseong01.bite.domain.common.facade.CommonStorageFacade;
import com.suseong01.bite.domain.auth.service.AuthMyService;
import com.suseong01.bite.domain.auth.service.AuthReauthTokenProvider;
import com.suseong01.bite.global.exception.GlobalExceptionHandler;
import com.suseong01.bite.global.security.LoginMember;

/**
 * API-AUTH-009 ~ API-AUTH-011, API-AUTH-014 의 경로, 응답 JSON, 입력 검증, 쿠키 삭제.
 * 보안 필터 없이 컨트롤러만 확인한다. 로그인 회원은 SecurityContext 에 직접 넣어 둔다.
 */
class AuthMyControllerTest {

	private final AuthReauthTokenProvider reauthProvider = new AuthReauthTokenProvider(jwtProperties());

	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);
		FakeAuthMyMapper myMapper = new FakeAuthMyMapper();
		myMapper.put(new FakeMember(7L, "bite@example.com", "라멘러버", passwordEncoder.encode("bite1234")));
		AuthMyService service = new AuthMyService(myMapper, new FakeAuthRefreshTokenMapper(), passwordEncoder,
			reauthProvider, org.mockito.Mockito.mock(CommonStorageFacade.class));

		SecurityContextHolder.getContext()
			.setAuthentication(new UsernamePasswordAuthenticationToken(new LoginMember(7L, "USER"), null, List.of()));

		mockMvc = MockMvcBuilders.standaloneSetup(
				new AuthMyController(service, new AuthRefreshCookieFactory(jwtProperties(), true)))
			.setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
			.setControllerAdvice(new GlobalExceptionHandler())
			.build();
	}

	@AfterEach
	void tearDown() {
		SecurityContextHolder.clearContext();
	}

	@Test
	@DisplayName("GET /api/me: 본인 프로필을 ApiResponse 로 준다")
	void getProfile() throws Exception {
		mockMvc.perform(get("/api/me"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.success").value(true))
			.andExpect(jsonPath("$.data.memberId").value(7))
			.andExpect(jsonPath("$.data.email").value("bite@example.com"))
			.andExpect(jsonPath("$.data.nickname").value("라멘러버"))
			.andExpect(jsonPath("$.data.role").value("USER"))
			.andExpect(jsonPath("$.data.hasPassword").value(true))
			.andExpect(jsonPath("$.data.hasGoogle").value(false))
			.andExpect(jsonPath("$.data.reviewCount").value(0))
			.andExpect(jsonPath("$.data.passwordHash").doesNotExist());
	}

	@Test
	@DisplayName("PATCH /api/me: 닉네임을 바꾼다. 앞뒤 공백은 지워서 저장한다")
	void changeNickname() throws Exception {
		mockMvc.perform(patch("/api/me").contentType(MediaType.APPLICATION_JSON).content("{\"nickname\":\" 국밥러버 \"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.memberId").value(7))
			.andExpect(jsonPath("$.data.nickname").value("국밥러버"));
	}

	@Test
	@DisplayName("PATCH /api/me: '탈퇴회원_'로 시작하는 닉네임은 400 INVALID_INPUT")
	void withdrawnPrefixNickname() throws Exception {
		mockMvc.perform(patch("/api/me").contentType(MediaType.APPLICATION_JSON).content("{\"nickname\":\"탈퇴회원_123\"}"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("INVALID_INPUT"));
	}

	@Test
	@DisplayName("PATCH /api/me: 닉네임이 너무 짧거나 공백뿐이면 400 INVALID_INPUT")
	void invalidNickname() throws Exception {
		for (String body : List.of("{\"nickname\":\"a\"}", "{\"nickname\":\"   \"}", "{}")) {
			mockMvc.perform(patch("/api/me").contentType(MediaType.APPLICATION_JSON).content(body))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_INPUT"));
		}
	}

	@Test
	@DisplayName("PUT /api/me/password: 변경하면 200 과 data=null")
	void changePassword() throws Exception {
		mockMvc.perform(put("/api/me/password").contentType(MediaType.APPLICATION_JSON)
				.content("{\"currentPassword\":\"bite1234\",\"newPassword\":\"newbite5678\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.success").value(true))
			.andExpect(jsonPath("$.data").doesNotExist());
	}

	@Test
	@DisplayName("PUT /api/me/password: 현재 비밀번호가 틀리면 401 LOGIN_FAILED")
	void wrongCurrentPassword() throws Exception {
		mockMvc.perform(put("/api/me/password").contentType(MediaType.APPLICATION_JSON)
				.content("{\"currentPassword\":\"wrong1234\",\"newPassword\":\"newbite5678\"}"))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value("LOGIN_FAILED"));
	}

	@Test
	@DisplayName("PUT /api/me/password: 새 비밀번호 규칙(8자 이상, 영문+숫자)을 어기면 400 INVALID_INPUT")
	void invalidNewPassword() throws Exception {
		for (String newPassword : List.of("short1", "abcdefgh", "12345678")) {
			mockMvc.perform(put("/api/me/password").contentType(MediaType.APPLICATION_JSON)
					.content("{\"currentPassword\":\"bite1234\",\"newPassword\":\"" + newPassword + "\"}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_INPUT"));
		}
	}

	@Test
	@DisplayName("DELETE /api/me: 탈퇴하면 200 과 함께 Refresh 쿠키를 지운다")
	void withdraw() throws Exception {
		String setCookie = mockMvc.perform(
				delete("/api/me").contentType(MediaType.APPLICATION_JSON).content("{\"password\":\"bite1234\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.success").value(true))
			.andReturn()
			.getResponse()
			.getHeader(HttpHeaders.SET_COOKIE);

		assertThat(setCookie).startsWith("refreshToken=").contains("Max-Age=0", "Path=/api/auth", "HttpOnly");
	}

	@Test
	@DisplayName("DELETE /api/me: 비밀번호가 틀리면 401 LOGIN_FAILED, 쿠키는 지우지 않는다")
	void withdrawWithWrongPassword() throws Exception {
		var response = mockMvc.perform(
				delete("/api/me").contentType(MediaType.APPLICATION_JSON).content("{\"password\":\"wrong1234\"}"))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value("LOGIN_FAILED"))
			.andReturn()
			.getResponse();

		assertThat(response.getHeader(HttpHeaders.SET_COOKIE)).isNull();
	}

	@Test
	@DisplayName("DELETE /api/me: 비밀번호와 reauthToken 을 둘 다 안 보내면 400 INVALID_INPUT")
	void withdrawWithoutPassword() throws Exception {
		mockMvc.perform(delete("/api/me").contentType(MediaType.APPLICATION_JSON).content("{}"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("INVALID_INPUT"));
	}

	@Test
	@DisplayName("DELETE /api/me: 유효한 reauthToken 만 보내도 탈퇴하고 Refresh 쿠키를 지운다")
	void withdrawWithReauthToken() throws Exception {
		String body = "{\"reauthToken\":\"" + reauthProvider.createWithdrawToken(7L) + "\"}";

		String setCookie = mockMvc.perform(delete("/api/me").contentType(MediaType.APPLICATION_JSON).content(body))
			.andExpect(status().isOk())
			.andReturn()
			.getResponse()
			.getHeader(HttpHeaders.SET_COOKIE);

		assertThat(setCookie).startsWith("refreshToken=").contains("Max-Age=0");
	}

	@Test
	@DisplayName("DELETE /api/me: reauthToken 이 틀리면 401 REAUTH_REQUIRED, 쿠키는 지우지 않는다")
	void withdrawWithBadReauthToken() throws Exception {
		var response = mockMvc.perform(delete("/api/me").contentType(MediaType.APPLICATION_JSON)
				.content("{\"reauthToken\":\"forged\"}"))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value("REAUTH_REQUIRED"))
			.andReturn()
			.getResponse();

		assertThat(response.getHeader(HttpHeaders.SET_COOKIE)).isNull();
	}
}
