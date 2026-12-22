package com.suseong01.bite.domain.review.controller;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.suseong01.bite.domain.review.service.ReviewMyListService;
import com.suseong01.bite.global.exception.GlobalExceptionHandler;
import com.suseong01.bite.global.response.PageResponse;
import com.suseong01.bite.global.security.LoginMember;

/**
 * API-REVIEW-009 경로·쿼리 파라미터·응답 JSON. 비로그인 차단은 SecurityConfig 가 맡는다.
 */
class ReviewMyControllerTest {

	private ReviewMyListService service;
	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		service = mock(ReviewMyListService.class);
		mockMvc = MockMvcBuilders.standaloneSetup(new ReviewMyController(service))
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
	@DisplayName("토큰의 회원 ID 와 필터를 서비스에 넘긴다")
	void list() throws Exception {
		when(service.list(7L, 2026, 3, new BigDecimal("3.5"), new BigDecimal("3.9"), "rating,desc", 0, 20))
			.thenReturn(PageResponse.of(List.of(), 0, 20, 0));

		mockMvc.perform(get("/api/me/reviews").param("year", "2026").param("categoryId", "3")
				.param("ratingMin", "3.5").param("ratingMax", "3.9").param("sort", "rating,desc")
				.param("page", "0").param("size", "20"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.items").isEmpty())
			.andExpect(jsonPath("$.data.totalCount").value(0));
	}

	@Test
	@DisplayName("숫자가 아닌 별점은 INVALID_INPUT")
	void typeMismatch() throws Exception {
		mockMvc.perform(get("/api/me/reviews").param("ratingMin", "abc"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("INVALID_INPUT"));
	}
}
