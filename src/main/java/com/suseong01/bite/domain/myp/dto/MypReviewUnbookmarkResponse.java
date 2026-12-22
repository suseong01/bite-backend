package com.suseong01.bite.domain.myp.dto;

/**
 * 리뷰 북마크 해제 응답. API-MYP-008
 */
public record MypReviewUnbookmarkResponse(Long reviewId, boolean bookmarked) {
}
