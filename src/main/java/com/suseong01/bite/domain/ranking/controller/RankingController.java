package com.suseong01.bite.domain.ranking.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.suseong01.bite.domain.ranking.dto.RankingListResponse;
import com.suseong01.bite.domain.ranking.service.RankingListService;
import com.suseong01.bite.global.response.ApiResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * 랭킹 조회 API. FUNC-RANKING-003, API-RANKING-001
 */
@Tag(name = "Ranking")
@RestController
@RequiredArgsConstructor
public class RankingController {

	private final RankingListService rankingListService;

	/** API-RANKING-001. 인증이 필요 없고, 로그인 여부로 응답이 달라지지 않는다 */
	@Operation(summary = "실시간 랭킹 조회",
		description = "지역·카테고리 조건의 실시간 랭킹 Top10 또는 Top100을 돌려준다. 매일 새벽 배치가 저장한 가장 최근 기준일의 "
			+ "순위를 읽기만 하며 요청 시점에 계산하지 않는다. 순위 변동(rankChange·isNew)은 직전 기준일과 비교한다.")
	@GetMapping("/api/rankings")
	public ApiResponse<RankingListResponse> list(
		@Parameter(description = "존재하는 region.id. 기본 1(전국). 시도·시군구 모두 가능")
		@RequestParam(required = false) Integer regionId,
		@Parameter(description = "0(전체) 또는 존재하는 category.id(기본·특화). 기본 0")
		@RequestParam(required = false) Integer categoryId,
		@Parameter(description = "10 또는 100. 기본 10")
		@RequestParam(required = false) Integer limit) {
		return ApiResponse.ok(rankingListService.list(regionId, categoryId, limit));
	}
}
