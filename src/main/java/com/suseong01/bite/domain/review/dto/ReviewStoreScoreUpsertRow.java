package com.suseong01.bite.domain.review.dto;

import java.math.BigDecimal;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * store_score UPSERT 값(소수 3자리). 가게 단순 평균·별점 분포는 저장하지 않는다. FUNC-RANKING-007
 */
@Getter
@AllArgsConstructor
public class ReviewStoreScoreUpsertRow {

	private Long storeId;
	private BigDecimal weightedScore;
	private int reviewCount;
	private int reviewerCount;
	private BigDecimal weightSum;

}
