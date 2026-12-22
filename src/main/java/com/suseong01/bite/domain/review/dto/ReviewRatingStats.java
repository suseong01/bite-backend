package com.suseong01.bite.domain.review.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * 내 평균 평점·별점 분포. FUNC-MYP-011
 */
public record ReviewRatingStats(BigDecimal myAvg, BigDecimal biteAvg, BigDecimal diff, int reviewCount,
	List<Bucket> distribution, OffsetDateTime calculatedAt) {

	public record Bucket(BigDecimal from, BigDecimal to, int count) {
	}
}
