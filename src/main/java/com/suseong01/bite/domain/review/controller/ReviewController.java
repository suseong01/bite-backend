package com.suseong01.bite.domain.review.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.suseong01.bite.domain.review.dto.ReviewCreateRequest;
import com.suseong01.bite.domain.review.dto.ReviewCreateResponse;
import com.suseong01.bite.domain.review.service.ReviewCreateService;
import com.suseong01.bite.global.response.ApiResponse;
import com.suseong01.bite.global.security.LoginMember;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * 리뷰 작성 API. FUNC-REVIEW-001, API-REVIEW-002
 */
@Tag(name = "Review")
@RestController
@RequiredArgsConstructor
public class ReviewController {

	private final ReviewCreateService reviewCreateService;

	/** API-REVIEW-002. 회원 ID 는 토큰에서만 받고 body 로 받지 않는다 */
	@Operation(summary = "리뷰 작성",
		description = "가게에 리뷰를 쓴다. 현재 위치가 가게 반경 500m 안(GPS)이거나 첨부 사진 중 하나의 촬영 위치가 반경 안(PHOTO)일 때만 "
			+ "등록되고, 좌표 없는 가게는 면제(EXEMPT)된다. 1인 1가게 1리뷰이며 사진은 먼저 업로드한 photoId 로 보낸다. "
			+ "현재 위치는 검증에만 쓰고 저장하지 않는다.")
	@PostMapping("/api/stores/{storeId}/reviews")
	public ApiResponse<ReviewCreateResponse> create(
		@AuthenticationPrincipal LoginMember loginMember,
		@PathVariable Long storeId,
		@RequestBody ReviewCreateRequest request) {
		return ApiResponse.ok(reviewCreateService.create(loginMember.memberId(), storeId, request));
	}
}
