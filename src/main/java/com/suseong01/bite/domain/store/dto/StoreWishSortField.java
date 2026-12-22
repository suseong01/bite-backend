package com.suseong01.bite.domain.store.dto;

/**
 * 저장 목록의 정렬 기준. 이 값만 SQL 정렬로 이어진다. FUNC-MYP-003
 */
public enum StoreWishSortField {

	/** 저장 시각 {@code wish.created_at} */
	CREATED_AT,

	/** 가중 평점 {@code store_score.weighted_score}. 리뷰 없음(null)은 방향과 관계없이 맨 뒤 */
	WEIGHTED_SCORE
}
