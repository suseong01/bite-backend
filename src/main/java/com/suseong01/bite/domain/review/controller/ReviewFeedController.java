package com.suseong01.bite.domain.review.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.suseong01.bite.domain.review.dto.ReviewFeedItem;
import com.suseong01.bite.domain.review.dto.ReviewLiveResponse;
import com.suseong01.bite.domain.review.service.ReviewFeedService;
import com.suseong01.bite.global.response.ApiResponse;
import com.suseong01.bite.global.response.PageResponse;
import com.suseong01.bite.global.security.LoginMember;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * 전체 리뷰 피드와 홈 실시간 리뷰 띠 API. FUNC-REVIEW-006, API-REVIEW-007, FUNC-REVIEW-008, API-REVIEW-008
 */
@Tag(name = "Review")
@RestController
@RequiredArgsConstructor
public class ReviewFeedController {

	private final ReviewFeedService reviewFeedService;

	/** API-REVIEW-007. 비회원도 호출할 수 있어 loginMember 는 null 일 수 있다 */
	@Operation(summary = "전체 리뷰 피드",
		description = "모든 가게의 공개 리뷰를 최신순으로 페이지 단위로 돌려준다. 가게 기본 카테고리로 거를 수 있다. "
			+ "로그인했으면 bookmarked·mine 을 채운다(비로그인은 false).")
	@GetMapping("/api/reviews")
	public ApiResponse<PageResponse<ReviewFeedItem>> feed(
		@AuthenticationPrincipal LoginMember loginMember,
		@Parameter(description = "FOLLOWING 이면 팔로우한 회원의 리뷰만. 로그인 필요")
		@RequestParam(required = false) String scope,
		@Parameter(description = "가게 기본 카테고리 ID")
		@RequestParam(required = false) Integer categoryId,
		@Parameter(description = "0부터. 기본 0")
		@RequestParam(required = false) Integer page,
		@Parameter(description = "1~50. 기본 20")
		@RequestParam(required = false) Integer size) {
		Long memberId = loginMember == null ? null : loginMember.memberId();
		return ApiResponse.ok(reviewFeedService.feed(memberId, scope, categoryId, page, size));
	}

	/** API-REVIEW-008 */
	@Operation(summary = "홈 실시간 리뷰 띠",
		description = "after 리뷰 ID 이후의 새 공개 리뷰를 최신순으로 돌려준다. 다음 호출에는 lastId 를 after 로 쓴다.")
	@GetMapping("/api/reviews/live")
	public ApiResponse<ReviewLiveResponse> live(
		@Parameter(description = "마지막으로 받은 리뷰 ID. 1 이상")
		@RequestParam(required = false) Long after,
		@Parameter(description = "1~20. 기본 20")
		@RequestParam(required = false) Integer limit) {
		return ApiResponse.ok(reviewFeedService.live(after, limit));
	}
}
