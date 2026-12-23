package com.suseong01.bite.domain.store.dto;

import java.math.BigDecimal;

/**
 * 검증을 마친 지도 범위 조회 조건. 좌표는 {@code store.lat·lng} 와 같은 소수 7자리다. FUNC-STORE-006
 *
 * @param categoryId 기본 카테고리 ID. 없으면 null
 * @param limit      최대 마커 수(1~500)
 */
public record StoreMapCondition(
	BigDecimal swLat,
	BigDecimal swLng,
	BigDecimal neLat,
	BigDecimal neLng,
	Integer categoryId,
	int limit) {

	/** 잘렸는지 알 수 있게 하나 더 읽는다 */
	public int fetchSize() {
		return limit + 1;
	}
}
