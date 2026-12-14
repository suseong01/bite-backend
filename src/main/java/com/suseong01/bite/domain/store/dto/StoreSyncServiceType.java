package com.suseong01.bite.domain.store.dto;

/**
 * 동기화 대상 공공데이터 인허가 업종(원본 서비스). FUNC-STORE-001
 * 같은 업태명이 업종마다 있을 수 있어 업태와 함께 보고 동기화 대상 여부를 정한다.
 */
public enum StoreSyncServiceType {

	/** 일반음식점: 업태 전체가 대상 */
	GENERAL_RESTAURANT,

	/** 휴게음식점: 허용 업태(카페류·패스트푸드)만 대상 */
	REST_RESTAURANT,

	/** 제과점영업: 업태 전체가 대상이며 모두 카페로 지정한다 */
	BAKERY
}
