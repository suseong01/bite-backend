package com.suseong01.bite.domain.review.dto;

import java.time.OffsetDateTime;

/**
 * 북마크한 리뷰 한 건: reviewCard 와 북마크 시각. FUNC-MYP-005
 */
public record ReviewBookmarkItem(ReviewCard card, OffsetDateTime bookmarkedAt) {
}
