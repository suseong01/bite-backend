package com.suseong01.bite.domain.myp.dto;

import java.time.OffsetDateTime;

/**
 * 리뷰 북마크 등록 응답. API-MYP-007
 */
public record MypReviewBookmarkResponse(Long reviewId, boolean bookmarked, OffsetDateTime bookmarkedAt) {
}
