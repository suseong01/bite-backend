package com.suseong01.bite.domain.store.controller;

import java.math.BigDecimal;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.suseong01.bite.domain.store.dto.StoreMapResponse;
import com.suseong01.bite.domain.store.dto.StoreNearbyResponse;
import com.suseong01.bite.domain.store.service.StoreMapService;
import com.suseong01.bite.domain.store.service.StoreNearbyService;
import com.suseong01.bite.global.response.ApiResponse;
import com.suseong01.bite.global.response.PageResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * 지도 범위·내 주변 API. 둘 다 인증이 필요 없다. FUNC-STORE-006, FUNC-STORE-007, API-STORE-003, API-STORE-004
 * 필수 파라미터 누락도 {@code INVALID_INPUT} 으로 응답하도록 {@code required = false} 로 받아 서비스에서 확인한다.
 */
@Tag(name = "Store")
@RestController
@RequiredArgsConstructor
public class StoreMapController {

	private final StoreMapService storeMapService;
	private final StoreNearbyService storeNearbyService;

	/** API-STORE-003 */
	@Operation(summary = "지도 범위 가게",
		description = "남서·북동 좌표 사각형 안의 영업 중(휴업 포함) 가게를 마커용 값만 돌려준다. 평점 높은 순으로 "
			+ "limit 개까지 주고, 더 있으면 truncated 가 true 다.")
	@GetMapping("/api/stores/map")
	public ApiResponse<StoreMapResponse> map(
		@Parameter(description = "남서쪽 위도. -90~90", required = true)
		@RequestParam(required = false) BigDecimal swLat,
		@Parameter(description = "남서쪽 경도. -180~180", required = true)
		@RequestParam(required = false) BigDecimal swLng,
		@Parameter(description = "북동쪽 위도. swLat 보다 커야 함", required = true)
		@RequestParam(required = false) BigDecimal neLat,
		@Parameter(description = "북동쪽 경도. swLng 보다 커야 함", required = true)
		@RequestParam(required = false) BigDecimal neLng,
		@Parameter(description = "기본 카테고리 ID")
		@RequestParam(required = false) Integer categoryId,
		@Parameter(description = "최대 마커 수 1~500. 기본 200")
		@RequestParam(required = false) Integer limit) {
		return ApiResponse.ok(storeMapService.findInBounds(swLat, swLng, neLat, neLng, categoryId, limit));
	}

	/** API-STORE-004. 받은 좌표는 저장하거나 로그에 남기지 않는다. */
	@Operation(summary = "내 주변 가게",
		description = "현재 위치에서 반경 안의 영업 중(휴업 포함) 가게를 가까운 순으로 페이지 단위로 돌려준다. "
			+ "위치는 저장하지 않는다.")
	@GetMapping("/api/stores/nearby")
	public ApiResponse<PageResponse<StoreNearbyResponse>> nearby(
		@Parameter(description = "현재 위치 위도. -90~90", required = true)
		@RequestParam(required = false) BigDecimal lat,
		@Parameter(description = "현재 위치 경도. -180~180", required = true)
		@RequestParam(required = false) BigDecimal lng,
		@Parameter(description = "반경(m). 500, 1000, 3000 중 하나", required = true)
		@RequestParam(required = false) Integer radius,
		@Parameter(description = "기본 카테고리 ID")
		@RequestParam(required = false) Integer categoryId,
		@Parameter(description = "0부터. 기본 0")
		@RequestParam(required = false) Integer page,
		@Parameter(description = "1~50. 기본 20")
		@RequestParam(required = false) Integer size) {
		return ApiResponse.ok(storeNearbyService.findNearby(lat, lng, radius, categoryId, page, size));
	}
}
