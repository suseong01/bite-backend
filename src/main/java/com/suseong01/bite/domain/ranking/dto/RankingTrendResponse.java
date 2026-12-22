package com.suseong01.bite.domain.ranking.dto;

import java.time.LocalDate;
import java.util.List;

import com.suseong01.bite.domain.store.dto.StoreCardResponse;

/**
 * 트렌드 조회 응답. 값이 없는 필드도 빼지 않고 null 로 보낸다. FUNC-RANKING-010, API-RANKING-002
 *
 * @param rankingDate 트렌드 기준일. 배치 전이면 null
 * @param items 순위 오름차순, 최대 10개
 * @param keywords 순위 오름차순, 최대 10개
 */
public record RankingTrendResponse(LocalDate rankingDate, RankingListResponse.Region region, List<Item> items,
	List<Keyword> keywords) {

	/**
	 * @param rankChange 직전 기준일 순위 − 오늘 순위. 신규 진입이거나 직전 기준일이 없으면 null
	 * @param isNew 직전 기준일 같은 지역 Top10에 없던 가게면 true. 직전 기준일 자체가 없으면 false
	 * @param newReviewCount 집계 기간 새 리뷰 수
	 */
	public record Item(int rank, Integer rankChange, boolean isNew, int newReviewCount, StoreCardResponse store) {

	}

	/** @param themeId THEME 이면 테마 ID, MENU 면 null */
	public record Keyword(int rank, String type, String keyword, Integer themeId, int reviewCount) {

	}
}
