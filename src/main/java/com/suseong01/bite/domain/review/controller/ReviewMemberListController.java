package com.suseong01.bite.domain.review.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.suseong01.bite.domain.review.dto.ReviewFeedItem;
import com.suseong01.bite.domain.review.service.ReviewMemberListService;
import com.suseong01.bite.global.response.ApiResponse;
import com.suseong01.bite.global.response.PageResponse;
import com.suseong01.bite.global.security.LoginMember;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * 리뷰어의 공개 리뷰 목록 API. FUNC-FOLLOW-003, API-FOLLOW-007
 */
@Tag(name = "Review")
@RestController
@RequiredArgsConstructor
public class ReviewMemberListController {

	private final ReviewMemberListService reviewMemberListService;

	/** API-FOLLOW-007. 비회원도 호출할 수 있어 loginMember 는 null 일 수 있다 */
	@Operation(summary = "리뷰어의 리뷰 목록")
	@GetMapping("/api/members/{memberId}/reviews")
	public ApiResponse<PageResponse<ReviewFeedItem>> list(@AuthenticationPrincipal LoginMember loginMember,
		@PathVariable Long memberId, @RequestParam(required = false) Integer page,
		@RequestParam(required = false) Integer size) {
		Long myId = loginMember == null ? null : loginMember.memberId();
		return ApiResponse.ok(reviewMemberListService.list(myId, memberId, page, size));
	}
}
