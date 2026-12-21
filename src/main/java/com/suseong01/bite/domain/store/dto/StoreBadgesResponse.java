package com.suseong01.bite.domain.store.dto;

import java.util.List;

/**
 * 가게 카드의 배지 묶음. FUNC-STORE-004, API-STORE-001
 *
 * @param ranking 최신 REALTIME 랭킹에서 가장 좋은 순위 1개. Top 100 밖이면 null
 * @param bite100 가장 최근 선정 연도의 BITE 100 선정(범위가 넓은 순). 없으면 []
 * @param awards  외부 수상. 없으면 []
 */
public record StoreBadgesResponse(Ranking ranking, List<Bite100> bite100, List<Award> awards) {

	/** 랭킹 배지 {@code {regionName, categoryName, rank}} */
	public record Ranking(String regionName, String categoryName, int rank) {
	}

	/** BITE 100 선정 {@code {year, regionName, categoryName, consecutiveYears}} */
	public record Bite100(int year, String regionName, String categoryName, int consecutiveYears) {
	}

	/** 외부 수상 {@code {awardType, grade, awardYear}} */
	public record Award(StoreAwardType awardType, String grade, int awardYear) {
	}
}
