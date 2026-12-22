package com.suseong01.bite.domain.follow.controller;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.suseong01.bite.domain.follow.dto.FollowMemberResponse;
import com.suseong01.bite.domain.follow.service.FollowQueryService;
import com.suseong01.bite.domain.follow.service.FollowService;
import com.suseong01.bite.global.exception.GlobalExceptionHandler;
import com.suseong01.bite.global.response.PageResponse;
import com.suseong01.bite.global.security.LoginMember;

/**
 * API-FOLLOW-001~005 경로·파라미터·응답 JSON. 보안 필터 없이 컨트롤러만 확인한다.
 */
class FollowControllerTest {

	private FollowService followService;
	private FollowQueryService queryService;
	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		followService = mock(FollowService.class);
		queryService = mock(FollowQueryService.class);
		mockMvc = MockMvcBuilders.standaloneSetup(new FollowController(followService, queryService))
			.setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
			.setControllerAdvice(new GlobalExceptionHandler())
			.build();
		SecurityContextHolder.getContext().setAuthentication(
			new UsernamePasswordAuthenticationToken(new LoginMember(7L, "USER"), null, List.of()));
	}

	@AfterEach
	void tearDown() {
		SecurityContextHolder.clearContext();
	}

	@Test
	@DisplayName("팔로우·언팔로우는 data=null 로 성공한다")
	void followAndUnfollow() throws Exception {
		mockMvc.perform(put("/api/me/followings/12"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data").value(Matchers.nullValue()));
		mockMvc.perform(delete("/api/me/followings/12"))
			.andExpect(status().isOk());

		verify(followService).follow(7L, 12L);
		verify(followService).unfollow(7L, 12L);
	}

	@Test
	@DisplayName("검색 결과의 필드 이름은 명세와 같다")
	void search() throws Exception {
		when(queryService.search(7L, "라멘", null, null)).thenReturn(PageResponse.of(
			List.of(new FollowMemberResponse(12L, "라멘장인", null, 3, true, false)), 0, 20, 1));

		mockMvc.perform(get("/api/members").param("nickname", "라멘"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.items[0].memberId").value(12))
			.andExpect(jsonPath("$.data.items[0].followedByMe").value(true))
			.andExpect(jsonPath("$.data.items[0].isMe").value(false));
	}

	@Test
	@DisplayName("숫자가 아닌 memberId 는 INVALID_INPUT")
	void typeMismatch() throws Exception {
		mockMvc.perform(put("/api/me/followings/abc"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("INVALID_INPUT"));
	}
}
