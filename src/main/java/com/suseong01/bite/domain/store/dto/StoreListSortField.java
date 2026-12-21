package com.suseong01.bite.domain.store.dto;

/**
 * 가게 목록의 정렬 기준. 요청의 {@code sort} 필드 이름과 1:1 로 대응하며 이 값만 SQL 정렬로 이어진다. FUNC-STORE-004
 */
public enum StoreListSortField {

	/** 가중 평점 {@code store_score.weighted_score}. 리뷰 없음(null)은 방향과 관계없이 맨 뒤 */
	WEIGHTED_SCORE("weightedScore"),

	/** 단순 평균 {@code store_score.raw_avg}. 리뷰 없음(null)은 방향과 관계없이 맨 뒤 */
	RAW_AVG("rawAvg"),

	/** 리뷰 수 {@code store_score.review_count}. 점수 행이 없으면 0 으로 본다 */
	REVIEW_COUNT("reviewCount"),

	/** 가게 등록일 {@code store.created_at} */
	CREATED_AT("createdAt");

	private final String param;

	StoreListSortField(String param) {
		this.param = param;
	}

	/** 요청 값(대소문자 구분)에 맞는 기준. 없으면 {@code null} */
	public static StoreListSortField fromParam(String param) {
		for (StoreListSortField field : values()) {
			if (field.param.equals(param)) {
				return field;
			}
		}
		return null;
	}
}
