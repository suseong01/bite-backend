package com.suseong01.bite.domain.store.controller;

import java.math.BigDecimal;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.suseong01.bite.domain.store.dto.StoreCardResponse;
import com.suseong01.bite.domain.store.dto.StoreSuggestionResponse;
import com.suseong01.bite.domain.store.service.StoreListService;
import com.suseong01.bite.domain.store.service.StoreSuggestionService;
import com.suseong01.bite.global.response.ApiResponse;
import com.suseong01.bite.global.response.PageResponse;
import com.suseong01.bite.global.security.LoginMember;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * 가게 목록·검색어 미리보기 API. FUNC-STORE-004, FUNC-STORE-005, API-STORE-001, API-STORE-002
 */
@Tag(name = "Store")
@RestController
@RequiredArgsConstructor
public class StoreController {

	private final StoreListService storeListService;
	private final StoreSuggestionService storeSuggestionService;

	/**
	 * API-STORE-001. 비회원도 호출할 수 있어 loginMember 는 null 일 수 있다(null 이면 최근 검색어를 저장하지 않는다).
	 */
	@Operation(summary = "가게 목록",
		description = "폐업이 아닌 가게(OPEN·휴업 SUSPENDED)를 지역·카테고리·평점·리뷰 수·수상·가게 이름으로 거르고 정렬해 "
			+ "페이지 단위로 돌려준다. 평점·리뷰 수는 일일 배치 값이다. 로그인한 회원이 keyword 로 첫 페이지를 조회하면 "
			+ "최근 검색어에 저장한다.")
	@GetMapping("/api/stores")
	public ApiResponse<PageResponse<StoreCardResponse>> list(
		@AuthenticationPrincipal LoginMember loginMember,
		@Parameter(description = "존재하는 region.id. 기본 1(전국). 시도를 고르면 그 아래 시군구까지 포함")
		@RequestParam(required = false) Integer regionId,
		@Parameter(description = "기본 카테고리 ID")
		@RequestParam(required = false) Integer categoryId,
		@Parameter(description = "특화 카테고리 ID. categoryId 와 함께 오면 그 하위여야 함")
		@RequestParam(required = false) Integer specialtyId,
		@Parameter(description = "가중 평점 하한. 1.0~5.0, 0.1 단위")
		@RequestParam(required = false) BigDecimal ratingMin,
		@Parameter(description = "가중 평점 상한. 1.0~5.0, 0.1 단위")
		@RequestParam(required = false) BigDecimal ratingMax,
		@Parameter(description = "최소 리뷰 수. 0 이상")
		@RequestParam(required = false) Integer minReviews,
		@Parameter(description = "가게 이름 부분 일치. 앞뒤 공백 제거 후 1~100자")
		@RequestParam(required = false) String keyword,
		@Parameter(description = "MICHELIN 또는 BLUE_RIBBON. 해당 외부 수상 이력이 있는 가게만")
		@RequestParam(required = false) String award,
		@Parameter(description = "weightedScore·rawAvg·reviewCount·createdAt 뒤에 ,asc 또는 ,desc. 기본 weightedScore,desc")
		@RequestParam(required = false) String sort,
		@Parameter(description = "0부터. 기본 0")
		@RequestParam(required = false) Integer page,
		@Parameter(description = "1~50. 기본 20")
		@RequestParam(required = false) Integer size) {
		Long memberId = loginMember == null ? null : loginMember.memberId();
		return ApiResponse.ok(storeListService.list(memberId, regionId, categoryId, specialtyId, ratingMin,
			ratingMax, minReviews, keyword, award, sort, page, size));
	}

	/**
	 * API-STORE-002. 인증이 필요 없고 최근 검색어를 저장하지 않는다.
	 */
	@Operation(summary = "검색어 미리보기",
		description = "검색창에 입력하는 동안 가게 이름에 검색어가 들어간 영업 중(휴업 포함) 가게를 최대 10개 돌려준다. "
			+ "이름이 검색어로 시작하는 가게가 먼저이고, 최근 검색어는 저장하지 않는다.")
	@GetMapping("/api/stores/suggestions")
	public ApiResponse<StoreSuggestionResponse> suggestions(
		@Parameter(description = "입력 중인 검색어. 앞뒤 공백 제거 후 1~100자", required = true)
		@RequestParam(required = false) String keyword,
		@Parameter(description = "최대 개수 1~10. 기본 8")
		@RequestParam(required = false) Integer limit) {
		return ApiResponse.ok(storeSuggestionService.suggest(keyword, limit));
	}
}
