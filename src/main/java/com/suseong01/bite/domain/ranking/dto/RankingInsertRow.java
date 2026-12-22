package com.suseong01.bite.domain.ranking.dto;

import java.math.BigDecimal;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * ranking INSERT 값. FUNC-RANKING-002
 * REALTIME 의 reviewCount 는 가게 리뷰 수, TREND 는 최근 7일 새 리뷰 수다.
 */
@Getter
@AllArgsConstructor
public class RankingInsertRow {

	private RankingType rankingType;
	private int regionId;
	private int categoryId;
	private int rankNo;
	private Long storeId;
	private BigDecimal weightedScore;
	private int reviewCount;

}
