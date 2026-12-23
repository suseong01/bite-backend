package com.suseong01.bite.domain.store.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import com.suseong01.bite.domain.store.dto.StoreRecentViewListResponse;
import com.suseong01.bite.domain.store.dto.StoreSearchHistoryDeleteResponse;
import com.suseong01.bite.domain.store.dto.StoreSearchHistoryResponse;
import com.suseong01.bite.domain.store.service.StoreRecentViewService;
import com.suseong01.bite.domain.store.service.StoreSearchHistoryService;
import com.suseong01.bite.global.response.ApiResponse;
import com.suseong01.bite.global.security.LoginMember;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * 최근 검색어·최근 본 가게 API. FUNC-STORE-016, API-STORE-010, API-STORE-011, API-STORE-012, API-STORE-013
 * 모두 로그인이 필요하고, 회원 ID 는 토큰에서만 받는다.
 */
@Tag(name = "Store")
@RestController
@RequiredArgsConstructor
public class StoreHistoryController {

	private final StoreSearchHistoryService searchHistoryService;
	private final StoreRecentViewService recentViewService;

	/** API-STORE-010 */
	@Operation(summary = "최근 검색어 목록", description = "내 최근 검색어를 최신순으로 최대 10개 돌려준다.")
	@GetMapping("/api/me/search-histories")
	public ApiResponse<StoreSearchHistoryResponse> searchHistories(
		@AuthenticationPrincipal LoginMember loginMember) {
		return ApiResponse.ok(searchHistoryService.findRecent(loginMember.memberId()));
	}

	/** API-STORE-011 */
	@Operation(summary = "최근 검색어 삭제",
		description = "내 검색 기록 하나를 지운다. 없는 기록과 남의 기록은 HISTORY_NOT_FOUND 다.")
	@DeleteMapping("/api/me/search-histories/{historyId}")
	public ApiResponse<Void> deleteSearchHistory(
		@AuthenticationPrincipal LoginMember loginMember,
		@PathVariable Long historyId) {
		searchHistoryService.delete(loginMember.memberId(), historyId);
		return ApiResponse.ok();
	}

	/** API-STORE-012 */
	@Operation(summary = "최근 검색어 전체 삭제", description = "내 검색 기록을 모두 지우고 지운 수를 돌려준다.")
	@DeleteMapping("/api/me/search-histories")
	public ApiResponse<StoreSearchHistoryDeleteResponse> deleteAllSearchHistories(
		@AuthenticationPrincipal LoginMember loginMember) {
		return ApiResponse.ok(searchHistoryService.deleteAll(loginMember.memberId()));
	}

	/** API-STORE-013 */
	@Operation(summary = "최근 본 가게",
		description = "내가 최근 상세를 본 가게를 최신순으로 최대 20개 돌려준다. 폐업 가게도 status=CLOSED 로 남긴다.")
	@GetMapping("/api/me/recent-views")
	public ApiResponse<StoreRecentViewListResponse> recentViews(@AuthenticationPrincipal LoginMember loginMember) {
		return ApiResponse.ok(recentViewService.findRecent(loginMember.memberId()));
	}
}
