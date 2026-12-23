package com.suseong01.bite.domain.review.controller;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.suseong01.bite.domain.review.dto.ReviewLiveResponse;
import com.suseong01.bite.domain.review.service.ReviewFeedService;
import com.suseong01.bite.global.exception.GlobalExceptionHandler;
import com.suseong01.bite.global.response.PageResponse;

/**
 * API-REVIEW-007·008 경로·쿼리 파라미터·응답 JSON. 보안 필터 없이 컨트롤러만 확인한다.
 */
class ReviewFeedControllerTest {

	private ReviewFeedService service;
	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		service = mock(ReviewFeedService.class);
		mockMvc = MockMvcBuilders.standaloneSetup(new ReviewFeedController(service))
			.setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
			.setControllerAdvice(new GlobalExceptionHandler())
			.build();
	}

	@Test
	@DisplayName("피드는 쿼리 파라미터를 서비스에 넘기고 페이지 응답으로 감싼다")
	void feed() throws Exception {
		when(service.feed(null, null, 3, 1, 10)).thenReturn(PageResponse.of(List.of(), 1, 10, 0));

		mockMvc.perform(get("/api/reviews").param("categoryId", "3").param("page", "1").param("size", "10"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.success").value(true))
			.andExpect(jsonPath("$.data.items").isEmpty())
			.andExpect(jsonPath("$.data.page").value(1));
	}

	@Test
	@DisplayName("실시간 띠는 리뷰가 없으면 lastId 를 null 로 내려준다")
	void live() throws Exception {
		when(service.live(null, null)).thenReturn(new ReviewLiveResponse(List.of(), null));

		mockMvc.perform(get("/api/reviews/live"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.items").isEmpty())
			.andExpect(jsonPath("$.data.lastId").value(Matchers.nullValue()));
		verify(service).live(null, null);
	}

	@Test
	@DisplayName("숫자가 아닌 after 는 INVALID_INPUT")
	void typeMismatch() throws Exception {
		mockMvc.perform(get("/api/reviews/live").param("after", "abc"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("INVALID_INPUT"));
	}
}
