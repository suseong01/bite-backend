package com.suseong01.bite.domain.myp.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

import com.suseong01.bite.domain.review.dto.ReviewRatingStats;

/**
 * MY 평균 평점·별점 분포 응답. API-MYP-012
 */
public record MypRatingStatsResponse(BigDecimal myAvg, BigDecimal biteAvg, BigDecimal diff, int reviewCount,
	List<ReviewRatingStats.Bucket> distribution, OffsetDateTime calculatedAt) {
}
