package com.suseong01.bite.domain.store.dto;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 내 주변 조회의 한 행(MyBatis 매핑). 가게 카드는 가게 ID 목록으로 따로 조립한다. FUNC-STORE-007
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class StoreNearbyRow {

	private Long storeId;
	/** 직선거리(m, 반올림) */
	private int distanceM;

}
