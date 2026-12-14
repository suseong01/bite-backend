package com.suseong01.bite.domain.store.dto;

/**
 * 공공데이터 한 행을 동기화한 결과. FUNC-STORE-001
 */
public enum StoreSyncOutcome {

	/** 새 가게로 INSERT */
	INSERTED,

	/** 있던 가게를 UPDATE */
	UPDATED,

	/** 있던 가게를 UPDATE하면서 영업 → 폐업으로 바꿈 */
	CLOSED,

	/** 동기화 대상이 아니라 건너뜀(대상 외 업태, store에 없는 폐업 가게). 실패 건이 아니다 */
	SKIPPED,

	/** 필수값 누락·지역 해석 불가·처리 오류. 실패 건으로 센다 */
	FAILED
}
