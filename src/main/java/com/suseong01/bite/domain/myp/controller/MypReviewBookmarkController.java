package com.suseong01.bite.domain.myp.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.suseong01.bite.domain.myp.dto.MypReviewBookmarkItemResponse;
import com.suseong01.bite.domain.myp.dto.MypReviewBookmarkResponse;
import com.suseong01.bite.domain.myp.dto.MypReviewUnbookmarkResponse;
import com.suseong01.bite.domain.myp.service.MypReviewBookmarkService;
import com.suseong01.bite.global.response.ApiResponse;
import com.suseong01.bite.global.response.PageResponse;
import com.suseong01.bite.global.security.LoginMember;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * 리뷰 북마크 API. FUNC-MYP-005, API-MYP-006~008
 */
@Tag(name = "MyPage")
@RestController
@RequiredArgsConstructor
public class MypReviewBookmarkController {

	private final MypReviewBookmarkService bookmarkService;

	/** API-MYP-006 */
	@Operation(summary = "북마크한 리뷰 목록", description = "북마크 최신순. 숨김 리뷰와 탈퇴 회원의 리뷰는 뺀다.")
	@GetMapping("/api/me/review-bookmarks")
	public ApiResponse<PageResponse<MypReviewBookmarkItemResponse>> list(
		@AuthenticationPrincipal LoginMember loginMember,
		@RequestParam(required = false) Integer page,
		@RequestParam(required = false) Integer size) {
		return ApiResponse.ok(bookmarkService.list(loginMember.memberId(), page, size));
	}

	/** API-MYP-007 */
	@Operation(summary = "리뷰 북마크", description = "이미 북마크했어도 성공이다.")
	@PutMapping("/api/me/review-bookmarks/{reviewId}")
	public ApiResponse<MypReviewBookmarkResponse> add(
		@AuthenticationPrincipal LoginMember loginMember,
		@PathVariable Long reviewId) {
		return ApiResponse.ok(bookmarkService.add(loginMember.memberId(), reviewId));
	}

	/** API-MYP-008 */
	@Operation(summary = "리뷰 북마크 해제", description = "북마크가 없어도 성공이다.")
	@DeleteMapping("/api/me/review-bookmarks/{reviewId}")
	public ApiResponse<MypReviewUnbookmarkResponse> remove(
		@AuthenticationPrincipal LoginMember loginMember,
		@PathVariable Long reviewId) {
		return ApiResponse.ok(bookmarkService.remove(loginMember.memberId(), reviewId));
	}
}
