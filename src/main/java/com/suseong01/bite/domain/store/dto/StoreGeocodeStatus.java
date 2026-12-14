package com.suseong01.bite.domain.store.dto;

/**
 * 가게 좌표 변환 결과 상태. FUNC-STORE-010
 * DB {@code store.geocode_status} 컬럼과 1:1로 대응한다.
 */
public enum StoreGeocodeStatus {

	/** 위경도 변환 성공, 국내 범위 안 */
	OK,

	/** 원본 좌표가 없음 */
	MISSING,

	/** 변환 오류이거나 결과가 국내 범위 밖 */
	FAILED
}
