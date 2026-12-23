package com.suseong01.bite.domain.ranking.controller;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.suseong01.bite.domain.ranking.dto.RankingAreaListResponse;
import com.suseong01.bite.domain.ranking.dto.RankingListResponse;
import com.suseong01.bite.domain.ranking.dto.RankingTrendResponse;
import com.suseong01.bite.domain.ranking.service.RankingAreaService;
import com.suseong01.bite.domain.ranking.service.RankingListService;
import com.suseong01.bite.domain.ranking.dto.RankingStoreResponse;
import com.suseong01.bite.domain.ranking.service.RankingTrendService;
import com.suseong01.bite.domain.store.dto.StoreBadgesResponse;
import com.suseong01.bite.domain.store.dto.StoreCardResponse;
import com.suseong01.bite.domain.store.dto.StoreStatus;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalErrorCode;
import com.suseong01.bite.global.exception.GlobalExceptionHandler;

/**
 * API-RANKING-001 경로·쿼리 파라미터·응답 JSON·에러 응답. 보안 필터 없이 컨트롤러만 확인한다.
 */
class RankingControllerTest {

	private RankingListService service;
	private RankingAreaService areaService;
	private RankingTrendService trendService;
	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		service = mock(RankingListService.class);
		areaService = mock(RankingAreaService.class);
		trendService = mock(RankingTrendService.class);
		mockMvc = MockMvcBuilders.standaloneSetup(new RankingController(service, areaService, trendService))
			.setControllerAdvice(new GlobalExceptionHandler())
			.build();
	}

	private RankingListResponse response() {
		StoreCardResponse card = new StoreCardResponse(2210L, "스시하루", "일식", "스시", "마포구", "합정", null, null, null,
			new BigDecimal("4.402"), 88, StoreStatus.OPEN,
			new StoreBadgesResponse(new StoreBadgesResponse.Ranking("마포구", "일식", 1), List.of(), List.of()));
		return new RankingListResponse(LocalDate.of(2026, 12, 10), OffsetDateTime.parse("2026-12-10T04:31:12+09:00"),
			new RankingListResponse.Region(15, "마포구"), new RankingListResponse.Category(3, "일식"),
			List.of(new RankingListResponse.Item(1, 2, false, new RankingStoreResponse(card, List.of("a.webp", "b.webp"))),
				new RankingListResponse.Item(2, null, true, new RankingStoreResponse(card, List.of()))));
	}

	@Test
	@DisplayName("쿼리 파라미터를 서비스에 넘기고 응답 필드를 명세대로 내려 보낸다")
	void returnsRanking() throws Exception {
		when(service.list(15, 3, 100)).thenReturn(response());

		mockMvc.perform(get("/api/rankings").param("regionId", "15").param("categoryId", "3").param("limit", "100"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.success").value(true))
			.andExpect(jsonPath("$.data.rankingDate").value("2026-12-10"))
			.andExpect(jsonPath("$.data.calculatedAt").value("2026-12-10T04:31:12+09:00"))
			.andExpect(jsonPath("$.data.region.regionId").value(15))
			.andExpect(jsonPath("$.data.region.name").value("마포구"))
			.andExpect(jsonPath("$.data.category.name").value("일식"))
			.andExpect(jsonPath("$.data.items[0].rank").value(1))
			.andExpect(jsonPath("$.data.items[0].rankChange").value(2))
			.andExpect(jsonPath("$.data.items[0].isNew").value(false))
			.andExpect(jsonPath("$.data.items[0].store.storeId").value(2210))
			.andExpect(jsonPath("$.data.items[0].store.areaName").value("합정"))
			.andExpect(jsonPath("$.data.items[0].store.thumbnailUrls[1]").value("b.webp"))
			.andExpect(jsonPath("$.data.items[1].store.thumbnailUrls").isEmpty())
			.andExpect(jsonPath("$.data.items[0].store.badges.ranking.rank").value(1))
			.andExpect(jsonPath("$.data.items[1].rankChange").doesNotExist())
			.andExpect(jsonPath("$.data.items[1].isNew").value(true));
	}

	@Test
	@DisplayName("파라미터를 안 주면 null 로 넘겨 서비스가 기본값을 적용한다")
	void omittedParams() throws Exception {
		when(service.list(null, null, null)).thenReturn(response());

		mockMvc.perform(get("/api/rankings")).andExpect(status().isOk());

		verify(service).list(null, null, null);
	}

	@Test
	@DisplayName("첫 배치 전 응답은 rankingDate·calculatedAt 이 null 이고 items 는 빈 배열이다")
	void beforeFirstBatch() throws Exception {
		when(service.list(null, null, null)).thenReturn(new RankingListResponse(null, null,
			new RankingListResponse.Region(1, "전국"), new RankingListResponse.Category(0, "전체"), List.of()));

		mockMvc.perform(get("/api/rankings"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.rankingDate").value((Object) null))
			.andExpect(jsonPath("$.data.calculatedAt").value((Object) null))
			.andExpect(jsonPath("$.data.items").isEmpty());
	}

	@Test
	@DisplayName("AC-003-04: 서비스가 INVALID_INPUT 을 던지면 400 이다")
	void invalidInput() throws Exception {
		when(service.list(1, 0, 50)).thenThrow(new BusinessException(GlobalErrorCode.INVALID_INPUT));

		mockMvc.perform(get("/api/rankings").param("limit", "50").param("regionId", "1").param("categoryId", "0"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.success").value(false))
			.andExpect(jsonPath("$.code").value("INVALID_INPUT"));
	}

	@Test
	@DisplayName("AC-003-04: 숫자가 아닌 파라미터는 400 INVALID_INPUT 이다")
	void nonNumeric() throws Exception {
		mockMvc.perform(get("/api/rankings").param("regionId", "abc"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("INVALID_INPUT"));
	}

	@Test
	@DisplayName("areaName 이 있으면 동네 랭킹을 조회한다")
	void areaRanking() throws Exception {
		when(service.listByArea(15, "홍대", null, null)).thenReturn(response());

		mockMvc.perform(get("/api/rankings").param("regionId", "15").param("areaName", "홍대"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.items[0].store.storeId").value(2210));
	}

	@Test
	@DisplayName("API-RANKING-003: 동네 목록 응답 필드")
	void areas() throws Exception {
		when(areaService.findAreas(2, null))
			.thenReturn(new RankingAreaListResponse(List.of(new RankingAreaListResponse.Item(15, "홍대", 3))));

		mockMvc.perform(get("/api/rankings/areas").param("regionId", "2"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.items[0].regionId").value(15))
			.andExpect(jsonPath("$.data.items[0].areaName").value("홍대"))
			.andExpect(jsonPath("$.data.items[0].storeCount").value(3));
	}

	@Test
	@DisplayName("API-RANKING-002: 트렌드 응답 필드")
	void trend() throws Exception {
		when(trendService.trend(15)).thenReturn(new RankingTrendResponse(LocalDate.of(2026, 12, 10),
			new RankingListResponse.Region(15, "마포구"),
			List.of(new RankingTrendResponse.Item(1, null, true, 14, response().items().get(0).store().card())),
			List.of(new RankingTrendResponse.Keyword(1, "MENU", "하이볼", null, 12))));

		mockMvc.perform(get("/api/rankings/trend").param("regionId", "15"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.rankingDate").value("2026-12-10"))
			.andExpect(jsonPath("$.data.items[0].isNew").value(true))
			.andExpect(jsonPath("$.data.items[0].newReviewCount").value(14))
			.andExpect(jsonPath("$.data.items[0].store.areaName").value("합정"))
			.andExpect(jsonPath("$.data.keywords[0].type").value("MENU"))
			.andExpect(jsonPath("$.data.keywords[0].themeId").value((Object) null));
	}
}
