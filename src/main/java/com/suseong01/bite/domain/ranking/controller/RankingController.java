package com.suseong01.bite.domain.ranking.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.suseong01.bite.domain.ranking.dto.RankingAreaListResponse;
import com.suseong01.bite.domain.ranking.dto.RankingListResponse;
import com.suseong01.bite.domain.ranking.dto.RankingTrendResponse;
import com.suseong01.bite.domain.ranking.service.RankingAreaService;
import com.suseong01.bite.domain.ranking.service.RankingListService;
import com.suseong01.bite.domain.ranking.service.RankingTrendService;
import com.suseong01.bite.global.response.ApiResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * 랭킹 조회 API. FUNC-RANKING-003, API-RANKING-001, API-RANKING-003, FUNC-RANKING-010, API-RANKING-002
 */
@Tag(name = "Ranking")
@RestController
@RequiredArgsConstructor
public class RankingController {

	private final RankingListService rankingListService;
	private final RankingAreaService rankingAreaService;
	private final RankingTrendService rankingTrendService;

	/** API-RANKING-001. 인증이 필요 없고, 로그인 여부로 응답이 달라지지 않는다 */
	@Operation(summary = "실시간 랭킹 조회",
		description = "지역·카테고리 조건의 실시간 랭킹 Top10 또는 Top100을 돌려준다. 매일 새벽 배치가 저장한 가장 최근 기준일의 "
			+ "순위를 읽기만 하며 요청 시점에 계산하지 않는다. 순위 변동(rankChange·isNew)은 직전 기준일과 비교한다. "
			+ "areaName 을 주면 그 시군구의 동네 가게만 요청 시점에 순위를 매기고 순위 변동은 주지 않는다.")
	@GetMapping("/api/rankings")
	public ApiResponse<RankingListResponse> list(
		@Parameter(description = "존재하는 region.id. 기본 1(전국). 시도·시군구 모두 가능. "
			+ "areaName 을 주면 서울·부산·대구·대전의 시군구")
		@RequestParam(required = false) Integer regionId,
		@Parameter(description = "동네 이름. API-RANKING-003 이 돌려준 값")
		@RequestParam(required = false) String areaName,
		@Parameter(description = "0(전체) 또는 존재하는 category.id(기본·특화). 기본 0")
		@RequestParam(required = false) Integer categoryId,
		@Parameter(description = "10 또는 100. 기본 10")
		@RequestParam(required = false) Integer limit) {
		if (areaName != null) {
			return ApiResponse.ok(rankingListService.listByArea(regionId, areaName, categoryId, limit));
		}
		return ApiResponse.ok(rankingListService.list(regionId, categoryId, limit));
	}

	/** API-RANKING-003. 인증이 필요 없다 */
	@Operation(summary = "랭킹 동네 목록 조회",
		description = "서울·부산·대구·대전에서 랭킹 후보 가게가 있는 동네를 가게 많은 순으로 돌려준다.")
	@GetMapping("/api/rankings/areas")
	public ApiResponse<RankingAreaListResponse> areas(
		@Parameter(description = "서울·부산·대구·대전의 시도 region.id. 필수")
		@RequestParam(required = false) Integer regionId,
		@Parameter(description = "0(전체) 또는 존재하는 category.id(기본·특화). 기본 0")
		@RequestParam(required = false) Integer categoryId) {
		return ApiResponse.ok(rankingAreaService.findAreas(regionId, categoryId));
	}

	/** API-RANKING-002. 인증이 필요 없다 */
	@Operation(summary = "현재 트렌드 조회",
		description = "최근 7일 새 리뷰가 많은 가게 Top10과 인기 키워드를 배치가 저장한 가장 최근 기준일 값으로 돌려준다.")
	@GetMapping("/api/rankings/trend")
	public ApiResponse<RankingTrendResponse> trend(
		@Parameter(description = "존재하는 region.id. 기본 1(전국)")
		@RequestParam(required = false) Integer regionId) {
		return ApiResponse.ok(rankingTrendService.trend(regionId));
	}
}
