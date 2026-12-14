package com.suseong01.bite.domain.store.dto;

/**
 * 가게 영업 상태. FUNC-STORE-002
 * 상수 순서는 DB ENUM 순서와 같게 둔다(SUSPENDED는 기존 DB에 즉시 반영되도록 끝에 추가).
 * DB {@code store.status} 컬럼과 1:1로 대응한다.
 */
public enum StoreStatus {

	/** 영업 중 */
	OPEN,

	/** 폐업 */
	CLOSED,

	/** 휴업. 공공데이터 영업상태코드 02이며, 탐색·랭킹·리뷰·찜에서는 영업 중과 같게 다룬다 */
	SUSPENDED
}
