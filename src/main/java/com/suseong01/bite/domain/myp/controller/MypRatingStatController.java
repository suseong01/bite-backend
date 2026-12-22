package com.suseong01.bite.domain.myp.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.suseong01.bite.domain.myp.dto.MypRatingStatsResponse;
import com.suseong01.bite.domain.myp.service.MypRatingStatService;
import com.suseong01.bite.global.response.ApiResponse;
import com.suseong01.bite.global.security.LoginMember;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * MY 평점 통계 API. FUNC-MYP-011, API-MYP-012
 */
@Tag(name = "MyPage")
@RestController
@RequiredArgsConstructor
public class MypRatingStatController {

	private final MypRatingStatService statService;

	/** API-MYP-012 */
	@Operation(summary = "내 평균 평점·별점 분포", description = "하루 1회 배치 값이다. 공개 리뷰가 하나도 없으면 BITE 평균은 null 이다.")
	@GetMapping("/api/me/rating-stats")
	public ApiResponse<MypRatingStatsResponse> ratingStats(@AuthenticationPrincipal LoginMember loginMember) {
		return ApiResponse.ok(statService.find(loginMember.memberId()));
	}
}
