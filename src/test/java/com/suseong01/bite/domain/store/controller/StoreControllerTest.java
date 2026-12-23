package com.suseong01.bite.domain.store.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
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

import com.suseong01.bite.domain.store.dto.StoreBadgesResponse;
import com.suseong01.bite.domain.store.dto.StoreImageSource;
import com.suseong01.bite.domain.store.dto.StoreCardResponse;
import com.suseong01.bite.domain.store.dto.StoreStatus;
import com.suseong01.bite.domain.store.dto.StoreSuggestionResponse;
import com.suseong01.bite.domain.store.service.StoreListService;
import com.suseong01.bite.domain.store.service.StoreSuggestionService;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalErrorCode;
import com.suseong01.bite.global.exception.GlobalExceptionHandler;
import com.suseong01.bite.global.response.PageResponse;
import com.suseong01.bite.global.security.LoginMember;

/**
 * API-STORE-001, API-STORE-002 경로·쿼리 파라미터·응답 JSON·에러 응답. 보안 필터 없이 컨트롤러만 확인한다.
 */
class StoreControllerTest {

	private StoreListService listService;
	private StoreSuggestionService suggestionService;
	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		listService = mock(StoreListService.class);
		suggestionService = mock(StoreSuggestionService.class);
		mockMvc = MockMvcBuilders.standaloneSetup(new StoreController(listService, suggestionService))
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

	private PageResponse<StoreCardResponse> onePage() {
		StoreCardResponse card = new StoreCardResponse(1024L, "멘야하나비 홍대점", "일식", "라멘", "마포구", "홍대",
			"서울 마포구 와우산로 00", "https://cdn.bite.example/reviews/88/1.webp", StoreImageSource.REVIEW,
			new BigDecimal("4.312"),
			57, StoreStatus.OPEN,
			new StoreBadgesResponse(new StoreBadgesResponse.Ranking("마포구", "일식", 2),
				List.of(new StoreBadgesResponse.Bite100(2026, "서울", "일식", 2)), List.of()));
		return PageResponse.of(List.of(card), 0, 20, 134);
	}

	@Test
	@DisplayName("비회원은 memberId null 로, 파라미터를 안 보내면 모두 null 로 서비스에 넘긴다")
	void listAnonymousWithoutParams() throws Exception {
		when(listService.list(any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any()))
			.thenReturn(onePage());

		mockMvc.perform(get("/api/stores"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.success").value(true));

		verify(listService).list(null, null, null, null, null, null, null, null, null, null, null, null);
	}

	@Test
	@DisplayName("로그인하면 토큰의 회원 ID 와 쿼리 파라미터를 그대로 서비스에 넘긴다")
	void listLoggedInWithParams() throws Exception {
		loginAs(7L);
		when(listService.list(any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any()))
			.thenReturn(onePage());

		mockMvc.perform(get("/api/stores")
				.param("regionId", "10").param("categoryId", "3").param("specialtyId", "21")
				.param("ratingMin", "4.0").param("ratingMax", "4.9").param("minReviews", "3")
				.param("keyword", "멘야").param("award", "MICHELIN")
				.param("sort", "weightedScore,desc").param("page", "1").param("size", "10"))
			.andExpect(status().isOk());

		verify(listService).list(7L, 10, 3, 21, new BigDecimal("4.0"), new BigDecimal("4.9"), 3, "멘야", "MICHELIN",
			"weightedScore,desc", 1, 10);
	}

	@Test
	@DisplayName("페이지 응답과 가게 카드·배지 필드를 JSON 으로 내려주고 값이 없는 필드는 null 이다")
	void listResponseShape() throws Exception {
		when(listService.list(any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any()))
			.thenReturn(onePage());

		mockMvc.perform(get("/api/stores"))
			.andExpect(jsonPath("$.data.page").value(0))
			.andExpect(jsonPath("$.data.size").value(20))
			.andExpect(jsonPath("$.data.totalCount").value(134))
			.andExpect(jsonPath("$.data.hasNext").value(true))
			.andExpect(jsonPath("$.data.items[0].storeId").value(1024))
			.andExpect(jsonPath("$.data.items[0].specialtyName").value("라멘"))
			.andExpect(jsonPath("$.data.items[0].areaName").value("홍대"))
			.andExpect(jsonPath("$.data.items[0].thumbnailUrl").value("https://cdn.bite.example/reviews/88/1.webp"))
			.andExpect(jsonPath("$.data.items[0].weightedScore").value(4.312))
			.andExpect(jsonPath("$.data.items[0].status").value("OPEN"))
			.andExpect(jsonPath("$.data.items[0].badges.ranking.rank").value(2))
			.andExpect(jsonPath("$.data.items[0].badges.bite100[0].year").value(2026))
			.andExpect(jsonPath("$.data.items[0].badges.bite100[0].consecutiveYears").value(2))
			.andExpect(jsonPath("$.data.items[0].badges.awards").isEmpty());
	}

	@Test
	@DisplayName("INVALID_SORT 는 400 으로, INVALID_INPUT 도 400 으로 응답한다 (AC-004-04)")
	void listErrors() throws Exception {
		when(listService.list(any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any()))
			.thenThrow(new BusinessException(GlobalErrorCode.INVALID_SORT));

		mockMvc.perform(get("/api/stores").param("sort", "name"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.success").value(false))
			.andExpect(jsonPath("$.code").value("INVALID_SORT"));

		// 같은 mock 을 다시 stubbing 하려면 먼저 비워야 한다(when() 호출이 기존 stubbing 에 걸려 예외를 던진다)
		reset(listService);
		when(listService.list(any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any()))
			.thenThrow(new BusinessException(GlobalErrorCode.INVALID_INPUT));

		mockMvc.perform(get("/api/stores").param("size", "51"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("INVALID_INPUT"));
	}

	@Test
	@DisplayName("숫자가 아닌 쿼리 값(regionId=abc, ratingMin=x)은 서비스까지 가지 않고 INVALID_INPUT")
	void listTypeMismatch() throws Exception {
		mockMvc.perform(get("/api/stores").param("regionId", "abc"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("INVALID_INPUT"));
		mockMvc.perform(get("/api/stores").param("ratingMin", "x"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("INVALID_INPUT"));
	}

	@Test
	@DisplayName("미리보기: keyword·limit 을 서비스에 넘기고 items 를 내려준다")
	void suggestions() throws Exception {
		when(suggestionService.suggest("멘야", 5)).thenReturn(new StoreSuggestionResponse(List.of(
			new StoreSuggestionResponse.Item(1024L, "멘야하나비 홍대점", "일식", "마포구", null))));

		mockMvc.perform(get("/api/stores/suggestions").param("keyword", "멘야").param("limit", "5"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.items[0].storeId").value(1024))
			.andExpect(jsonPath("$.data.items[0].name").value("멘야하나비 홍대점"))
			.andExpect(jsonPath("$.data.items[0].categoryName").value("일식"))
			.andExpect(jsonPath("$.data.items[0].regionName").value("마포구"))
			.andExpect(jsonPath("$.data.items[0].areaName").value((Object) null));
	}

	@Test
	@DisplayName("미리보기: keyword 를 안 보내면 서비스가 INVALID_INPUT 으로 거절하고, limit 가 숫자가 아니면 400")
	void suggestionsErrors() throws Exception {
		when(suggestionService.suggest(any(), any())).thenThrow(new BusinessException(GlobalErrorCode.INVALID_INPUT));

		mockMvc.perform(get("/api/stores/suggestions"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("INVALID_INPUT"));
		mockMvc.perform(get("/api/stores/suggestions").param("keyword", "멘야").param("limit", "x"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("INVALID_INPUT"));
	}
}
