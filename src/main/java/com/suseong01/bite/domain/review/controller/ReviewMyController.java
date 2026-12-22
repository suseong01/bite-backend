package com.suseong01.bite.domain.review.controller;

import java.math.BigDecimal;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.suseong01.bite.domain.review.dto.ReviewMyItem;
import com.suseong01.bite.domain.review.service.ReviewMyListService;
import com.suseong01.bite.global.response.ApiResponse;
import com.suseong01.bite.global.response.PageResponse;
import com.suseong01.bite.global.security.LoginMember;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * 내 리뷰 목록 API. FUNC-REVIEW-009, API-REVIEW-009
 */
@Tag(name = "Review")
@RestController
@RequiredArgsConstructor
public class ReviewMyController {

	private final ReviewMyListService reviewMyListService;

	/** API-REVIEW-009. 회원 ID 는 토큰에서만 받는다 */
	@Operation(summary = "내 리뷰 목록",
		description = "내가 쓴 리뷰를 연도·기본 카테고리·별점 구간으로 거르고 최신순 또는 별점순으로 돌려준다. "
			+ "숨김 리뷰도 status 와 함께 보여 준다.")
	@GetMapping("/api/me/reviews")
	public ApiResponse<PageResponse<ReviewMyItem>> list(
		@AuthenticationPrincipal LoginMember loginMember,
		@Parameter(description = "작성 연도(KST). 2000~올해")
		@RequestParam(required = false) Integer year,
		@Parameter(description = "가게 기본 카테고리 ID")
		@RequestParam(required = false) Integer categoryId,
		@Parameter(description = "별점 하한(포함). 1.0~5.0")
		@RequestParam(required = false) BigDecimal ratingMin,
		@Parameter(description = "별점 상한(포함). 1.0~5.0")
		@RequestParam(required = false) BigDecimal ratingMax,
		@Parameter(description = "createdAt·rating 뒤에 ,asc 또는 ,desc. 기본 createdAt,desc")
		@RequestParam(required = false) String sort,
		@Parameter(description = "0부터. 기본 0")
		@RequestParam(required = false) Integer page,
		@Parameter(description = "1~50. 기본 20")
		@RequestParam(required = false) Integer size) {
		return ApiResponse.ok(reviewMyListService.list(loginMember.memberId(), year, categoryId, ratingMin,
			ratingMax, sort, page, size));
	}
}
