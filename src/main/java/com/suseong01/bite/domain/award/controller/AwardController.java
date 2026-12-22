package com.suseong01.bite.domain.award.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.suseong01.bite.domain.award.dto.AwardGroupListResponse;
import com.suseong01.bite.domain.award.dto.AwardSelectionResponse;
import com.suseong01.bite.domain.award.dto.AwardYearListResponse;
import com.suseong01.bite.domain.award.service.AwardQueryService;
import com.suseong01.bite.global.response.ApiResponse;
import com.suseong01.bite.global.response.PageResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * BITE 100 조회 API. 인증이 필요 없다. FUNC-AWARD-002, API-AWARD-001, API-AWARD-002, API-AWARD-003
 */
@Tag(name = "BITE 100")
@RestController
@RequiredArgsConstructor
public class AwardController {

	private final AwardQueryService awardQueryService;

	@Operation(summary = "BITE 100 선정 연도 목록", description = "선정 결과가 있는 연도를 최신순으로 돌려준다.")
	@GetMapping("/api/bite100/years")
	public ApiResponse<AwardYearListResponse> years() {
		return ApiResponse.ok(awardQueryService.years());
	}

	@Operation(summary = "BITE 100 분야·지역 카드", description = "선정 연도의 지역 × 분야 조합과 선정 가게 수를 돌려준다.")
	@GetMapping("/api/bite100/groups")
	public ApiResponse<AwardGroupListResponse> groups(
		@Parameter(description = "선정 연도. 필수")
		@RequestParam(required = false) Integer year,
		@Parameter(description = "이 지역 카드만")
		@RequestParam(required = false) Integer regionId,
		@Parameter(description = "이 분야 카드만. 0은 전체")
		@RequestParam(required = false) Integer categoryId) {
		return ApiResponse.ok(awardQueryService.groups(year, regionId, categoryId));
	}

	@Operation(summary = "BITE 100 선정 명단", description = "조합의 선정 가게를 가게 이름순으로 돌려준다. 순위는 없다.")
	@GetMapping("/api/bite100/selections")
	public ApiResponse<PageResponse<AwardSelectionResponse>> selections(
		@Parameter(description = "선정 연도. 필수")
		@RequestParam(required = false) Integer year,
		@Parameter(description = "선정 지역. 기본 1(전국)")
		@RequestParam(required = false) Integer regionId,
		@Parameter(description = "선정 분야. 기본 0(전체)")
		@RequestParam(required = false) Integer categoryId,
		@Parameter(description = "0 이상, 기본 0")
		@RequestParam(required = false) Integer page,
		@Parameter(description = "1~50, 기본 20")
		@RequestParam(required = false) Integer size) {
		return ApiResponse.ok(awardQueryService.selections(year, regionId, categoryId, page, size));
	}
}
