package com.suseong01.bite.domain.review.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.suseong01.bite.domain.review.dto.ReviewListItem;
import com.suseong01.bite.domain.review.service.ReviewListService;
import com.suseong01.bite.global.response.ApiResponse;
import com.suseong01.bite.global.response.PageResponse;
import com.suseong01.bite.global.security.LoginMember;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * 가게별 리뷰 목록 API. FUNC-REVIEW-005, API-REVIEW-003
 */
@Tag(name = "Review")
@RestController
@RequiredArgsConstructor
public class ReviewListController {

	private final ReviewListService reviewListService;

	/**
	 * API-REVIEW-003. 비회원도 호출할 수 있어 loginMember 는 null 일 수 있다(null 이면 bookmarked·mine 은 false).
	 */
	@Operation(summary = "가게별 리뷰 목록",
		description = "가게의 공개 리뷰를 최신순·별점순·반영도순으로 페이지 단위로 돌려준다. 숨김 리뷰와 탈퇴 회원 리뷰는 뺀다. "
			+ "로그인했으면 bookmarked·mine 을 채운다(비로그인은 false). 폐업 가게도 기존 리뷰를 보여 준다.")
	@GetMapping("/api/stores/{storeId}/reviews")
	public ApiResponse<PageResponse<ReviewListItem>> list(
		@AuthenticationPrincipal LoginMember loginMember,
		@PathVariable Long storeId,
		@Parameter(description = "createdAt·rating·weight 뒤에 ,asc 또는 ,desc. 기본 createdAt,desc")
		@RequestParam(required = false) String sort,
		@Parameter(description = "0부터. 기본 0")
		@RequestParam(required = false) Integer page,
		@Parameter(description = "1~50. 기본 20")
		@RequestParam(required = false) Integer size) {
		Long memberId = loginMember == null ? null : loginMember.memberId();
		return ApiResponse.ok(reviewListService.list(memberId, storeId, sort, page, size));
	}
}
