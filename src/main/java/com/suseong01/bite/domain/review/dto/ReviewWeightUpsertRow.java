package com.suseong01.bite.domain.review.dto;

import java.math.BigDecimal;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * review_weight UPSERT 값. FUNC-RANKING-006
 */
@Getter
@AllArgsConstructor
public class ReviewWeightUpsertRow {

	private Long reviewId;
	private BigDecimal adjustedRating;
	private BigDecimal weight;
	private BigDecimal burstFactor;

}
