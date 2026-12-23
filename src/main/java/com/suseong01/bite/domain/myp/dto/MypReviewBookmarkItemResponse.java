package com.suseong01.bite.domain.myp.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

import com.suseong01.bite.domain.review.dto.ReviewCreateResponse;

/**
 * 북마크한 리뷰 항목: reviewCard + bookmarkedAt. API-MYP-006
 */
public record MypReviewBookmarkItemResponse(
	Long reviewId,
	BigDecimal rating,
	String content,
	List<String> menus,
	List<ReviewCreateResponse.Photo> photos,
	OffsetDateTime createdAt,
	ReviewCreateResponse.Reviewer reviewer,
	ReviewCreateResponse.Store store,
	OffsetDateTime bookmarkedAt) {
}
