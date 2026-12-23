package com.suseong01.bite.domain.common.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.suseong01.bite.domain.common.dto.CommonRegionListResponse;
import com.suseong01.bite.domain.common.service.RegionService;
import com.suseong01.bite.global.response.ApiResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * 전국 > 시도 > 시군구 지역을 트리로 조회한다. API-COMMON-002 (인증 불필요)
 */
@Tag(name = "Common")
@RestController
@RequestMapping("/api/regions")
@RequiredArgsConstructor
public class RegionController {

	private final RegionService regionService;

	@Operation(summary = "지역 트리 조회", description = "전국(COUNTRY) > 시도(SIDO) > 시군구(SIGUNGU) 지역 트리를 돌려준다.")
	@GetMapping
	public ApiResponse<CommonRegionListResponse> getRegions() {
		return ApiResponse.ok(regionService.getRegionTree());
	}
}
