package com.suseong01.bite.domain.store.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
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

import com.suseong01.bite.domain.store.dto.StoreBadgesResponse;
import com.suseong01.bite.domain.store.dto.StoreDetailResponse;
import com.suseong01.bite.domain.store.dto.StoreImageSource;
import com.suseong01.bite.domain.store.dto.StoreStatus;
import com.suseong01.bite.domain.store.exception.StoreErrorCode;
import com.suseong01.bite.domain.store.service.StoreDetailService;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalErrorCode;
import com.suseong01.bite.global.exception.GlobalExceptionHandler;
import com.suseong01.bite.global.security.LoginMember;

/**
 * API-STORE-005 경로·응답 JSON·에러 응답. 보안 필터 없이 컨트롤러만 확인한다.
 */
class StoreDetailControllerTest {

	private StoreDetailService detailService;
	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		detailService = mock(StoreDetailService.class);
		mockMvc = MockMvcBuilders.standaloneSetup(new StoreDetailController(detailService))
			.setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
			.setControllerAdvice(new GlobalExceptionHandler())
			.build();
	}

	@AfterEach
	void tearDown() {
		SecurityContextHolder.clearContext();
	}

	private void loginAs(long memberId) {
		SecurityContextHolder.getContext().setAuthentication(
			new UsernamePasswordAuthenticationToken(new LoginMember(memberId, "USER"), null, List.of()));
	}

	private StoreDetailResponse openStore(StoreDetailResponse.My my) {
		return new StoreDetailResponse(1024L, "멘야하나비 홍대점", "일식", "라멘", "마포구", "홍대", "서울 마포구 와우산로 00",
			"서울 마포구 서교동 000", "02-000-0000", "https://place.map.kakao.com/00000000", StoreStatus.OPEN, null,
			new BigDecimal("37.5563120"), new BigDecimal("126.9236410"),
			List.of(new StoreDetailResponse.Photo(301L, "https://cdn.bite.example/reviews/880/1.webp", 880L)),
			"https://cdn.bite.example/reviews/880/1.webp", StoreImageSource.REVIEW,
			new StoreDetailResponse.Score(new BigDecimal("4.312"), 57, 55,
				OffsetDateTime.parse("2026-12-10T04:12:00+09:00")),
			new StoreBadgesResponse(new StoreBadgesResponse.Ranking("마포구", "일식", 2), List.of(), List.of()), my);
	}

	@Test
	@DisplayName("비회원: memberId null 로 서비스를 부르고 응답 필드가 명세대로 나온다")
	void anonymous() throws Exception {
		when(detailService.get(any(), eq(1024L))).thenReturn(openStore(null));

		mockMvc.perform(get("/api/stores/1024"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.success").value(true))
			.andExpect(jsonPath("$.data.storeId").value(1024))
			.andExpect(jsonPath("$.data.name").value("멘야하나비 홍대점"))
			.andExpect(jsonPath("$.data.categoryName").value("일식"))
			.andExpect(jsonPath("$.data.specialtyName").value("라멘"))
			.andExpect(jsonPath("$.data.regionName").value("마포구"))
			.andExpect(jsonPath("$.data.areaName").value("홍대"))
			.andExpect(jsonPath("$.data.roadAddress").value("서울 마포구 와우산로 00"))
			.andExpect(jsonPath("$.data.jibunAddress").value("서울 마포구 서교동 000"))
			.andExpect(jsonPath("$.data.phone").value("02-000-0000"))
			.andExpect(jsonPath("$.data.kakaoPlaceUrl").value("https://place.map.kakao.com/00000000"))
			.andExpect(jsonPath("$.data.status").value("OPEN"))
			.andExpect(jsonPath("$.data.closedAt").doesNotExist())
			.andExpect(jsonPath("$.data.lat").value(37.556312))
			.andExpect(jsonPath("$.data.lng").value(126.923641))
			.andExpect(jsonPath("$.data.photos[0].photoId").value(301))
			.andExpect(jsonPath("$.data.photos[0].url").value("https://cdn.bite.example/reviews/880/1.webp"))
			.andExpect(jsonPath("$.data.photos[0].reviewId").value(880))
			.andExpect(jsonPath("$.data.imageUrl").value("https://cdn.bite.example/reviews/880/1.webp"))
			.andExpect(jsonPath("$.data.imageSource").value("REVIEW"))
			.andExpect(jsonPath("$.data.score.weightedScore").value(4.312))
			.andExpect(jsonPath("$.data.score.reviewCount").value(57))
			.andExpect(jsonPath("$.data.score.reviewerCount").value(55))
			.andExpect(jsonPath("$.data.score.calculatedAt").value("2026-12-10T04:12:00+09:00"))
			.andExpect(jsonPath("$.data.badges.ranking.rank").value(2))
			.andExpect(jsonPath("$.data.badges.bite100").isEmpty())
			.andExpect(jsonPath("$.data.badges.awards").isEmpty())
			.andExpect(jsonPath("$.data.my").doesNotExist());
		verify(detailService).get(null, 1024L);
	}

	@Test
	@DisplayName("로그인 회원: memberId 를 서비스에 넘기고 my 가 내려온다")
	void member() throws Exception {
		loginAs(7L);
		when(detailService.get(eq(7L), eq(1024L)))
			.thenReturn(openStore(new StoreDetailResponse.My(true, 55L, true, 880L)));

		mockMvc.perform(get("/api/stores/1024"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.my.wished").value(true))
			.andExpect(jsonPath("$.data.my.wishId").value(55))
			.andExpect(jsonPath("$.data.my.reviewed").value(true))
			.andExpect(jsonPath("$.data.my.reviewId").value(880));
		verify(detailService).get(7L, 1024L);
	}

	@Test
	@DisplayName("폐업 가게: status=CLOSED, closedAt 은 yyyy-MM-dd 이고 평점·좌표 null 도 그대로 나온다")
	void closedStore() throws Exception {
		StoreDetailResponse closed = new StoreDetailResponse(3001L, "옛날분식", "분식", null, "종로구", null,
			"서울 종로구 종로 00", null, null, null, StoreStatus.CLOSED, LocalDate.of(2026, 11, 30), null, null,
			List.of(), null, null, new StoreDetailResponse.Score(null, 0, 0, null),
			new StoreBadgesResponse(null, List.of(), List.of()), null);
		when(detailService.get(any(), eq(3001L))).thenReturn(closed);

		mockMvc.perform(get("/api/stores/3001"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.status").value("CLOSED"))
			.andExpect(jsonPath("$.data.closedAt").value("2026-11-30"))
			.andExpect(jsonPath("$.data.lat").doesNotExist())
			.andExpect(jsonPath("$.data.photos").isEmpty())
			.andExpect(jsonPath("$.data.score.reviewCount").value(0))
			.andExpect(jsonPath("$.data.score.weightedScore").doesNotExist())
			.andExpect(jsonPath("$.data.badges.ranking").doesNotExist());
	}

	@Test
	@DisplayName("STORE_NOT_FOUND 는 404")
	void storeNotFound() throws Exception {
		when(detailService.get(any(), eq(9999L))).thenThrow(new BusinessException(StoreErrorCode.STORE_NOT_FOUND));

		mockMvc.perform(get("/api/stores/9999"))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.success").value(false))
			.andExpect(jsonPath("$.code").value("STORE_NOT_FOUND"));
	}

	@Test
	@DisplayName("서비스의 INVALID_INPUT 은 400")
	void invalidInput() throws Exception {
		reset(detailService);
		when(detailService.get(any(), eq(0L))).thenThrow(new BusinessException(GlobalErrorCode.INVALID_INPUT));

		mockMvc.perform(get("/api/stores/0"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("INVALID_INPUT"));
	}

	@Test
	@DisplayName("숫자가 아닌 storeId 는 서비스를 부르기 전에 400 INVALID_INPUT")
	void nonNumericStoreId() throws Exception {
		mockMvc.perform(get("/api/stores/abc"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("INVALID_INPUT"));
	}
}
