package com.suseong01.bite.domain.review.dto;

/**
 * 리뷰 공개 상태. FUNC-REVIEW-003
 * DB {@code review.status} ENUM, API-REVIEW-004 응답 {@code status}와 1:1로 대응한다.
 */
public enum ReviewStatus {

	/** 공개 */
	VISIBLE,

	/** 관리자가 숨김. 작성자·관리자에게만 보인다 */
	HIDDEN
}
