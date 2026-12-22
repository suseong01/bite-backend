package com.suseong01.bite.domain.myp.controller;

import java.math.BigDecimal;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.suseong01.bite.domain.myp.dto.MypReviewMapClustersResponse;
import com.suseong01.bite.domain.myp.dto.MypReviewMapPinsResponse;
import com.suseong01.bite.domain.myp.dto.MypReviewMapSummaryResponse;
import com.suseong01.bite.domain.myp.service.MypReviewMapService;
import com.suseong01.bite.domain.review.dto.ReviewMapArea;
import com.suseong01.bite.global.response.ApiResponse;
import com.suseong01.bite.global.security.LoginMember;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * 내 리뷰 지도 API. FUNC-MYP-006·008·010, API-MYP-009~011
 */
@Tag(name = "MyPage")
@RestController
@RequiredArgsConstructor
public class MypReviewMapController {

	private final MypReviewMapService mapService;

	/** API-MYP-009 */
	@Operation(summary = "내 리뷰 지도 지역 묶음", description = "서울은 구, 그 외는 시도로 묶는다. 좌표 없는 가게는 뺀다.")
	@GetMapping("/api/me/review-map/clusters")
	public ApiResponse<MypReviewMapClustersResponse> clusters(
		@AuthenticationPrincipal LoginMember loginMember,
		@RequestParam(required = false) Integer year,
		@RequestParam(required = false) Integer categoryId) {
		return ApiResponse.ok(mapService.clusters(loginMember.memberId(), year, categoryId));
	}

	/** API-MYP-010 */
	@Operation(summary = "내 리뷰 지도 가게 핀",
		description = "regionId 또는 화면 영역(swLat·swLng·neLat·neLng) 중 하나만 보낸다. 최대 500개이며 넘으면 truncated=true 다.")
	@GetMapping("/api/me/review-map/pins")
	public ApiResponse<MypReviewMapPinsResponse> pins(
		@AuthenticationPrincipal LoginMember loginMember,
		@RequestParam(required = false) Integer regionId,
		@RequestParam(required = false) BigDecimal swLat,
		@RequestParam(required = false) BigDecimal swLng,
		@RequestParam(required = false) BigDecimal neLat,
		@RequestParam(required = false) BigDecimal neLng,
		@RequestParam(required = false) Integer year,
		@RequestParam(required = false) Integer categoryId) {
		ReviewMapArea area = new ReviewMapArea(regionId, swLat, swLng, neLat, neLng);
		return ApiResponse.ok(mapService.pins(loginMember.memberId(), area, year, categoryId));
	}

	/** API-MYP-011 */
	@Operation(summary = "내 리뷰 지도 평균 별점 요약", description = "지도와 같은 조건으로 계산한다. 리뷰가 없으면 avgRating 은 null 이다.")
	@GetMapping("/api/me/review-map/summary")
	public ApiResponse<MypReviewMapSummaryResponse> summary(
		@AuthenticationPrincipal LoginMember loginMember,
		@RequestParam(required = false) Integer year,
		@RequestParam(required = false) Integer categoryId,
		@RequestParam(required = false) Integer regionId) {
		return ApiResponse.ok(mapService.summary(loginMember.memberId(), year, categoryId, regionId));
	}
}
