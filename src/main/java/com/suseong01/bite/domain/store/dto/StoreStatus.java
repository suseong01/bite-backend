package com.suseong01.bite.domain.store.dto;

/**
 * 가게 영업 상태. FUNC-STORE-002
 * DB {@code store.status} 컬럼과 1:1로 대응한다.
 */
public enum StoreStatus {

	/** 영업 중 */
	OPEN,

	/** 폐업 */
	CLOSED
}
