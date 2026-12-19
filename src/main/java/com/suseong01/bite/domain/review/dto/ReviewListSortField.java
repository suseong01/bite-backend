package com.suseong01.bite.domain.review.dto;

/**
 * 가게별 리뷰 목록의 정렬 기준. 요청의 {@code sort} 필드 이름과 1:1 로 대응하며 이 값만 SQL 정렬로 이어진다. FUNC-REVIEW-005
 */
public enum ReviewListSortField {

	/** 작성 시각 {@code review.created_at} */
	CREATED_AT("createdAt"),

	/** 별점 {@code review.rating} */
	RATING("rating"),

	/** 반영도 {@code review_weight.weight}. 배치 전 리뷰(null)는 방향과 관계없이 맨 뒤 */
	WEIGHT("weight");

	private final String param;

	ReviewListSortField(String param) {
		this.param = param;
	}

	/** 요청 값(대소문자 구분)에 맞는 기준. 없으면 {@code null} */
	public static ReviewListSortField fromParam(String param) {
		for (ReviewListSortField field : values()) {
			if (field.param.equals(param)) {
				return field;
			}
		}
		return null;
	}
}
