package com.suseong01.bite.domain.ranking.dto;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

import com.suseong01.bite.domain.store.dto.StoreCardResponse;

/**
 * 실시간 랭킹 조회 응답. 값이 없는 필드도 빼지 않고 null 로 보낸다. FUNC-RANKING-003, API-RANKING-001
 *
 * @param rankingDate 랭킹 기준일. 랭킹 배치가 한 번도 성공하지 않았으면 null
 * @param calculatedAt 기준일 랭킹 배치 완료 시각(+09:00). rankingDate 가 null 이면 null
 * @param items 순위 오름차순. 후보가 없으면 빈 목록
 */
public record RankingListResponse(LocalDate rankingDate, OffsetDateTime calculatedAt, Region region,
	Category category, List<Item> items) {

	/** 요청한 지역 */
	public record Region(int regionId, String name) {

	}

	/** 요청한 카테고리. categoryId 0 의 이름은 "전체" */
	public record Category(int categoryId, String name) {

	}

	/**
	 * @param rankChange 직전 기준일 같은 조건 순위 − 오늘 순위(양수 상승·음수 하락·0 유지). 신규 진입이거나 직전 기준일이 없으면 null
	 * @param isNew 직전 기준일 같은 조건 목록에 없던 가게면 true. 직전 기준일 자체가 없으면 모두 false
	 * @param store 가게 카드(storeCard)
	 */
	public record Item(int rank, Integer rankChange, boolean isNew, StoreCardResponse store) {

	}
}
