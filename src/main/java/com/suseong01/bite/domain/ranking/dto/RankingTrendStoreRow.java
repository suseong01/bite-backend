package com.suseong01.bite.domain.ranking.dto;

import java.math.BigDecimal;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 최근 7일 새 리뷰를 가게별로 센 결과(MyBatis 매핑). 트렌드 Top10 의 입력. FUNC-RANKING-002
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class RankingTrendStoreRow {

	private Long storeId;
	private int regionId;
	private int sidoId;
	/** 기간 안 반영 리뷰 수 */
	private int newReviewCount;
	/** store_score 가 없으면 null */
	private BigDecimal weightedScore;

}
