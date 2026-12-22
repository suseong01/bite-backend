package com.suseong01.bite.domain.myp.controller;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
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

import com.suseong01.bite.domain.myp.service.MypReviewMapService;
import com.suseong01.bite.domain.review.dto.ReviewMapArea;
import com.suseong01.bite.domain.review.dto.ReviewMapCluster;
import com.suseong01.bite.domain.review.dto.ReviewMapPin;
import com.suseong01.bite.domain.review.dto.ReviewMapPins;
import com.suseong01.bite.domain.review.dto.ReviewMapSummary;
import com.suseong01.bite.domain.review.facade.ReviewFacade;
import com.suseong01.bite.domain.store.dto.StoreStatus;
import com.suseong01.bite.global.exception.GlobalExceptionHandler;
import com.suseong01.bite.global.security.LoginMember;

/**
 * API-MYP-009~011 의 경로·파라미터·응답 JSON. facade 만 대역이다.
 */
class MypReviewMapControllerTest {

	private static final long ME = 7L;
	private static final OffsetDateTime TIME = OffsetDateTime.of(2026, 12, 6, 19, 20, 1, 0, ZoneOffset.ofHours(9));

	private ReviewFacade facade;
	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		facade = mock(ReviewFacade.class);
		mockMvc = MockMvcBuilders.standaloneSetup(new MypReviewMapController(new MypReviewMapService(facade)))
			.setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
			.setControllerAdvice(new GlobalExceptionHandler())
			.build();
		SecurityContextHolder.getContext().setAuthentication(
			new UsernamePasswordAuthenticationToken(new LoginMember(ME, "USER"), null, List.of()));
	}

	@AfterEach
	void tearDown() {
		SecurityContextHolder.clearContext();
	}

	@Test
	@DisplayName("지역 묶음 응답")
	void clusters() throws Exception {
		when(facade.findMapClusters(ME, 2026, 3)).thenReturn(List.of(new ReviewMapCluster(12, "마포구",
			new BigDecimal("37.5"), new BigDecimal("126.9"), 1, new BigDecimal("4.25"),
			List.of(new ReviewMapCluster.Store(101L, "가게", new BigDecimal("4.5"))))));

		mockMvc.perform(get("/api/me/review-map/clusters?year=2026&categoryId=3"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.items[0].regionId").value(12))
			.andExpect(jsonPath("$.data.items[0].avgRating").value(4.25))
			.andExpect(jsonPath("$.data.items[0].stores[0].myRating").value(4.5));
	}

	@Test
	@DisplayName("핀은 regionId 를 넘기고, 숫자가 아닌 값은 INVALID_INPUT 이다")
	void pins() throws Exception {
		when(facade.findMapPins(ME, new ReviewMapArea(12, null, null, null, null), null, null))
			.thenReturn(new ReviewMapPins(List.of(new ReviewMapPin(1024L, 880L, "가게", new BigDecimal("37.5"),
				new BigDecimal("126.9"), 3, StoreStatus.CLOSED, new BigDecimal("4.5"), TIME, null, "본문")), false));

		mockMvc.perform(get("/api/me/review-map/pins?regionId=12"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.items[0].reviewId").value(880))
			.andExpect(jsonPath("$.data.items[0].status").value("CLOSED"))
			.andExpect(jsonPath("$.data.items[0].createdAt").value("2026-12-06T19:20:01+09:00"))
			.andExpect(jsonPath("$.data.truncated").value(false));
		mockMvc.perform(get("/api/me/review-map/pins?swLat=abc"))
			.andExpect(jsonPath("$.code").value("INVALID_INPUT"));
	}

	@Test
	@DisplayName("요약은 리뷰가 없으면 avgRating 이 null 이다 (AC-MYP-008-03)")
	void summary() throws Exception {
		when(facade.findMapSummary(ME, null, null, null)).thenReturn(new ReviewMapSummary(null, 0));

		mockMvc.perform(get("/api/me/review-map/summary"))
			.andExpect(jsonPath("$.data.avgRating").value((Object) null))
			.andExpect(jsonPath("$.data.reviewCount").value(0));
	}
}
