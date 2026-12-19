package com.suseong01.bite.domain.review.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.suseong01.bite.domain.review.dto.ReviewCreateRequest;
import com.suseong01.bite.domain.review.dto.ReviewCreateResponse;
import com.suseong01.bite.domain.review.dto.ReviewDetailResponse;
import com.suseong01.bite.domain.review.dto.ReviewUpdateRequest;
import com.suseong01.bite.domain.review.service.ReviewCreateService;
import com.suseong01.bite.domain.review.service.ReviewDeleteService;
import com.suseong01.bite.domain.review.service.ReviewDetailService;
import com.suseong01.bite.domain.review.service.ReviewUpdateService;
import com.suseong01.bite.global.response.ApiResponse;
import com.suseong01.bite.global.security.LoginMember;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * 리뷰 작성·상세·수정·삭제 API. FUNC-REVIEW-001, API-REVIEW-002, FUNC-REVIEW-003, API-REVIEW-004, API-REVIEW-005,
 * FUNC-REVIEW-004, API-REVIEW-006
 */
@Tag(name = "Review")
@RestController
@RequiredArgsConstructor
public class ReviewController {

	private final ReviewCreateService reviewCreateService;
	private final ReviewDetailService reviewDetailService;
	private final ReviewUpdateService reviewUpdateService;
	private final ReviewDeleteService reviewDeleteService;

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

	/**
	 * API-REVIEW-004. 비회원도 호출할 수 있어 loginMember 는 null 일 수 있다(null 이면 bookmarked·mine 은 false).
	 */
	@Operation(summary = "리뷰 상세",
		description = "리뷰 한 건의 상세를 돌려준다. 리뷰 수정 화면을 채울 때도 쓴다. 숨김 리뷰는 작성자 본인과 관리자만 볼 수 있고, "
			+ "탈퇴 회원의 리뷰는 아무에게도 보이지 않는다(REVIEW_NOT_FOUND). 로그인했으면 bookmarked·mine 을 채운다.")
	@GetMapping("/api/reviews/{reviewId}")
	public ApiResponse<ReviewDetailResponse> detail(
		@AuthenticationPrincipal LoginMember loginMember,
		@PathVariable Long reviewId) {
		Long memberId = loginMember == null ? null : loginMember.memberId();
		String role = loginMember == null ? null : loginMember.role();
		return ApiResponse.ok(reviewDetailService.get(memberId, role, reviewId));
	}

	/** API-REVIEW-005. 회원 ID 는 토큰에서만 받고 body 로 받지 않는다 */
	@Operation(summary = "리뷰 수정",
		description = "내 리뷰의 별점·본문·메뉴·특화 카테고리·사진 구성과 순서를 고친다. 폼 전체를 다시 보내는 전체 교체(PUT)이고 "
			+ "위치 인증은 다시 하지 않는다. 숨김 처리된 내 리뷰도 고칠 수 있으며 status 는 그대로다. 수정된 상세를 돌려준다.")
	@PutMapping("/api/reviews/{reviewId}")
	public ApiResponse<ReviewDetailResponse> update(
		@AuthenticationPrincipal LoginMember loginMember,
		@PathVariable Long reviewId,
		@RequestBody ReviewUpdateRequest request) {
		return ApiResponse.ok(reviewUpdateService.update(loginMember.memberId(), reviewId, request));
	}

	/** API-REVIEW-006. 회원 ID 는 토큰에서만 받는다 */
	@Operation(summary = "리뷰 삭제",
		description = "내 리뷰를 실제로 삭제한다. 메뉴·사진·북마크·신고·반영도가 함께 지워지고 사진 S3 객체도 지운다. "
			+ "숨김 처리된 내 리뷰와 제재 중인 회원도 삭제할 수 있다. 가게 평점은 다음 새벽 배치에서 반영된다.")
	@DeleteMapping("/api/reviews/{reviewId}")
	public ApiResponse<Void> delete(
		@AuthenticationPrincipal LoginMember loginMember,
		@PathVariable Long reviewId) {
		reviewDeleteService.delete(loginMember.memberId(), reviewId);
		return ApiResponse.ok(null);
	}
}
