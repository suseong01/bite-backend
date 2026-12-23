package com.suseong01.bite.domain.store.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * 지도 범위 안 마커 목록. FUNC-STORE-006, API-STORE-003
 *
 * @param items     마커 목록. 없으면 빈 목록
 * @param truncated 범위 안 가게가 limit 보다 많아 일부만 담았으면 true
 */
public record StoreMapResponse(List<Item> items, boolean truncated) {

	/**
	 * 마커 하나. 값이 없는 필드도 빼지 않고 null 로 보낸다.
	 *
	 * @param weightedScore 가중 평점(소수 셋째 자리). 리뷰가 없거나 배치 전이면 null
	 * @param rankBadge     최신 REALTIME 랭킹 Top 100 에 든 가게면 true
	 */
	public record Item(
		Long storeId,
		String name,
		BigDecimal lat,
		BigDecimal lng,
		int categoryId,
		BigDecimal weightedScore,
		boolean rankBadge) {
	}
}
