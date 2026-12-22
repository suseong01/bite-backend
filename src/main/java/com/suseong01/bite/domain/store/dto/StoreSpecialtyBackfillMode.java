package com.suseong01.bite.domain.store.dto;

/**
 * 특화 카테고리 일괄 분류 실행 방식. FUNC-COMMON-002
 */
public enum StoreSpecialtyBackfillMode {

	/** 실행하지 않는다(기본값) */
	OFF,
	/** 아무것도 쓰지 않고 바뀔 내용만 보고서로 남긴다 */
	DRY_RUN,
	/** 특화 카테고리를 쓰고 되돌릴 수 있게 변경 기록을 남긴다 */
	APPLY,
	/** 변경 기록을 읽어 이전 값으로 되돌린다 */
	ROLLBACK

}
