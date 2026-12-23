package com.suseong01.bite.domain.review.dto;

import java.math.BigDecimal;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * reviewer_expertise UPSERT 값. FUNC-RANKING-006
 */
@Getter
@AllArgsConstructor
public class ReviewerExpertiseUpsertRow {

	private Long memberId;
	private Integer categoryId;
	private int reviewCount;
	private BigDecimal weight;

}
