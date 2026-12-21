package com.suseong01.bite.domain.review.dto;

import java.math.BigDecimal;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

/**
 * reviewer_stat UPSERT 값(소수 3자리). FUNC-RANKING-006
 */
@Getter
@AllArgsConstructor
@Builder
public class ReviewerStatUpsertRow {

	private Long memberId;
	private int reviewCount;
	private BigDecimal avgRating;
	private BigDecimal shrunkAvg;
	private BigDecimal biasOffset;
	private int followerCount;
	private BigDecimal followerFactor;
	private BigDecimal discrimination;
	private BigDecimal agreement;
	private int comparableCount;
	/** 0.5점 단위 8구간 개수 JSON */
	private String ratingDist;

}
