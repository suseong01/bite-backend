package com.suseong01.bite.domain.myp.controller;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.suseong01.bite.domain.myp.service.MypRatingStatService;
import com.suseong01.bite.domain.review.dto.ReviewRatingStats;
import com.suseong01.bite.domain.review.facade.ReviewFacade;
import com.suseong01.bite.global.security.LoginMember;

/**
 * API-MYP-012 의 경로·응답 JSON. facade 만 대역이다.
 */
class MypRatingStatControllerTest {

	@AfterEach
	void tearDown() {
		SecurityContextHolder.clearContext();
	}

	@Test
	@DisplayName("평점 통계 응답")
	void ratingStats() throws Exception {
		ReviewFacade facade = mock(ReviewFacade.class);
		MockMvc mockMvc = MockMvcBuilders
			.standaloneSetup(new MypRatingStatController(new MypRatingStatService(facade)))
			.setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
			.build();
		SecurityContextHolder.getContext().setAuthentication(
			new UsernamePasswordAuthenticationToken(new LoginMember(7L, "USER"), null, List.of()));
		OffsetDateTime time = OffsetDateTime.of(2026, 12, 10, 4, 0, 1, 0, ZoneOffset.ofHours(9));
		when(facade.findRatingStats(7L)).thenReturn(new ReviewRatingStats(new BigDecimal("3.54"),
			new BigDecimal("3.84"), new BigDecimal("-0.30"), 21,
			List.of(new ReviewRatingStats.Bucket(new BigDecimal("1.0"), new BigDecimal("1.4"), 0)), time));

		mockMvc.perform(get("/api/me/rating-stats"))
			.andExpect(jsonPath("$.data.myAvg").value(3.54))
			.andExpect(jsonPath("$.data.diff").value(-0.3))
			.andExpect(jsonPath("$.data.distribution[0].to").value(1.4))
			.andExpect(jsonPath("$.data.calculatedAt").value("2026-12-10T04:00:01+09:00"));
	}
}
