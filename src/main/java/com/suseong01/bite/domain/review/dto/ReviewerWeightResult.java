package com.suseong01.bite.domain.review.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * 리뷰어 가중치 계산 결과. 저장 전 값이다. FUNC-RANKING-006
 *
 * @param globalAverage 전체 반영 리뷰의 별점 평균 μg. 반영 리뷰가 없으면 null
 */
public record ReviewerWeightResult(BigDecimal globalAverage, List<ReviewerStatUpsertRow> stats,
	List<ReviewerExpertiseUpsertRow> expertise, List<ReviewWeightUpsertRow> weights) {

	public static ReviewerWeightResult empty() {
		return new ReviewerWeightResult(null, List.of(), List.of(), List.of());
	}
}
