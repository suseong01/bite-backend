package com.suseong01.bite.domain.store.dto;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 가게의 랭킹 배지 한 행(MyBatis 매핑). 최신 REALTIME 랭킹 중 가장 좋은 순위. FUNC-STORE-004
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class StoreRankingBadgeRow {

	private Long storeId;
	private String regionName;
	private String categoryName;
	private int rankNo;

}
