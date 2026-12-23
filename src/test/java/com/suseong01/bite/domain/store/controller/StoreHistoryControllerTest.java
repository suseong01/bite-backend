package com.suseong01.bite.domain.store.controller;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
import com.suseong01.bite.domain.store.dto.StoreRecentViewListResponse;
import com.suseong01.bite.domain.store.dto.StoreRecentViewResponse;
import com.suseong01.bite.domain.store.dto.StoreSearchHistoryDeleteResponse;
import com.suseong01.bite.domain.store.dto.StoreSearchHistoryResponse;
import com.suseong01.bite.domain.store.dto.StoreStatus;
import com.suseong01.bite.domain.store.exception.StoreErrorCode;
import com.suseong01.bite.domain.store.service.StoreRecentViewService;
import com.suseong01.bite.domain.store.service.StoreSearchHistoryService;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalExceptionHandler;
import com.suseong01.bite.global.security.LoginMember;

/**
 * API-STORE-010~013 경로·응답 JSON·에러 응답. 보안 필터 없이 컨트롤러만 확인한다.
 */
class StoreHistoryControllerTest {

	private static final long MEMBER_ID = 7L;

	private StoreSearchHistoryService historyService;
	private StoreRecentViewService recentViewService;
	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		historyService = mock(StoreSearchHistoryService.class);
		recentViewService = mock(StoreRecentViewService.class);
		mockMvc = MockMvcBuilders.standaloneSetup(new StoreHistoryController(historyService, recentViewService))
			.setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
			.setControllerAdvice(new GlobalExceptionHandler())
			.build();
		SecurityContextHolder.getContext().setAuthentication(
			new UsernamePasswordAuthenticationToken(new LoginMember(MEMBER_ID, "USER"), null, List.of()));
	}

	@AfterEach
	void tearDown() {
		SecurityContextHolder.clearContext();
	}

	@Test
	@DisplayName("최근 검색어 목록")
	void searchHistories() throws Exception {
		when(historyService.findRecent(MEMBER_ID)).thenReturn(new StoreSearchHistoryResponse(List.of(
			new StoreSearchHistoryResponse.Item(41L, "라멘", OffsetDateTime.parse("2026-12-10T13:20:00+09:00")))));

		mockMvc.perform(get("/api/me/search-histories"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.items[0].historyId").value(41))
			.andExpect(jsonPath("$.data.items[0].keyword").value("라멘"))
			.andExpect(jsonPath("$.data.items[0].searchedAt").exists());
	}

	@Test
	@DisplayName("개별 삭제는 data 가 null 이다")
	void deleteOne() throws Exception {
		mockMvc.perform(delete("/api/me/search-histories/41"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.success").value(true))
			.andExpect(jsonPath("$.data").isEmpty());

		verify(historyService).delete(MEMBER_ID, 41L);
	}

	@Test
	@DisplayName("없거나 남의 기록은 404 HISTORY_NOT_FOUND")
	void deleteNotFound() throws Exception {
		doThrow(new BusinessException(StoreErrorCode.HISTORY_NOT_FOUND)).when(historyService)
			.delete(MEMBER_ID, 99L);

		mockMvc.perform(delete("/api/me/search-histories/99"))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value("HISTORY_NOT_FOUND"));
	}

	@Test
	@DisplayName("숫자가 아닌 historyId 는 INVALID_INPUT")
	void deleteNotANumber() throws Exception {
		mockMvc.perform(delete("/api/me/search-histories/abc"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("INVALID_INPUT"));
	}

	@Test
	@DisplayName("전체 삭제는 deletedCount 를 돌려준다")
	void deleteAll() throws Exception {
		when(historyService.deleteAll(MEMBER_ID)).thenReturn(new StoreSearchHistoryDeleteResponse(7));

		mockMvc.perform(delete("/api/me/search-histories"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.deletedCount").value(7));
	}

	@Test
	@DisplayName("최근 본 가게: 가게 카드 필드를 펼쳐 viewedAt 과 함께 보낸다")
	void recentViews() throws Exception {
		when(recentViewService.findRecent(MEMBER_ID)).thenReturn(new StoreRecentViewListResponse(List.of(
			new StoreRecentViewResponse(3001L, "옛날분식", "분식", null, "종로구", null, "서울 종로구 종로 00", null, null,
				null, 0, StoreStatus.CLOSED, new StoreBadgesResponse(null, List.of(), List.of()),
				OffsetDateTime.parse("2026-12-08T09:15:00+09:00")))));

		mockMvc.perform(get("/api/me/recent-views"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.items[0].storeId").value(3001))
			.andExpect(jsonPath("$.data.items[0].status").value("CLOSED"))
			.andExpect(jsonPath("$.data.items[0].specialtyName").hasJsonPath())
			.andExpect(jsonPath("$.data.items[0].viewedAt").exists());
	}
}
