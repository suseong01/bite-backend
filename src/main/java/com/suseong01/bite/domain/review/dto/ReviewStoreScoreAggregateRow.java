package com.suseong01.bite.domain.review.dto;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 가게별 반영 리뷰 집계(MyBatis 매핑, review ⨝ member ⨝ review_weight). FUNC-RANKING-007
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class ReviewStoreScoreAggregateRow {

	private Long storeId;
	private int reviewCount;
	private int reviewerCount;
	/** Σ weight */
	private double weightSum;
	/** Σ (weight × adjusted_rating) */
	private double weightedSum;
	/** 사용자가 준 원래 별점의 산술 평균(보정·가중 없음) */
	private double rawAvg;

}
