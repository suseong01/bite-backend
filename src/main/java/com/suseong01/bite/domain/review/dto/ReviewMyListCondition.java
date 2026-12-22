package com.suseong01.bite.domain.review.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 검증을 마친 내 리뷰 목록 조회 조건. 매퍼에 그대로 넘긴다. FUNC-REVIEW-009
 * 정렬은 enum 두 개로만 표현하므로 사용자 입력 문자열이 SQL 에 들어가지 않는다.
 *
 * @param memberId    로그인 회원 ID
 * @param createdFrom 작성 시각 하한(포함). year 필터가 없으면 null
 * @param createdTo   작성 시각 상한(제외). year 필터가 없으면 null
 * @param categoryId  가게 기본 카테고리. 없으면 null
 * @param ratingMin   별점 하한(포함). 없으면 null
 * @param ratingMax   별점 상한(포함). 없으면 null
 */
public record ReviewMyListCondition(
	Long memberId,
	LocalDateTime createdFrom,
	LocalDateTime createdTo,
	Integer categoryId,
	BigDecimal ratingMin,
	BigDecimal ratingMax,
	ReviewListSortField sortField,
	ReviewListSortDirection sortDirection,
	int page,
	int size) {

	/** SQL {@code LIMIT} 에 넘길 건너뛸 행 수 */
	public long offset() {
		return (long) page * size;
	}
}
