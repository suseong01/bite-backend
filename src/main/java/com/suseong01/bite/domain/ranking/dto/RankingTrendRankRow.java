package com.suseong01.bite.domain.ranking.dto;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 저장된 트렌드 랭킹 한 줄(MyBatis 매핑, ranking TREND). FUNC-RANKING-010
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class RankingTrendRankRow {

	private int rankNo;
	private Long storeId;
	/** TREND 행의 review_count 는 집계 기간 새 리뷰 수다 */
	private int newReviewCount;

}
