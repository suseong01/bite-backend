package com.suseong01.bite.domain.store.dto;

import java.math.BigDecimal;

/**
 * 검증을 마친 가게 목록 조회 조건. 매퍼에 그대로 넘긴다. FUNC-STORE-004
 * 정렬은 enum 두 개로만 표현하므로 사용자 입력 문자열이 SQL 에 들어가지 않는다.
 *
 * @param regionId       지역 ID. 전국(1)이면 지역 조건을 걸지 않는다. 시도면 하위 시군구를 포함한다
 * @param categoryId     기본 카테고리 ID. 없으면 null
 * @param specialtyId    특화 카테고리 ID. 없으면 null
 * @param ratingMin      가중 평점 하한. 없으면 null
 * @param ratingMax      가중 평점 상한. 없으면 null
 * @param minReviews     최소 리뷰 수. 없으면 null
 * @param keyword        앞뒤 공백을 지운 검색어. 없으면 null (최근 검색어로 저장하는 값)
 * @param keywordPattern LIKE 특수문자를 이스케이프한 검색어(이스케이프 문자 {@code !}). 없으면 null
 * @param award          외부 수상 필터. 없으면 null
 * @param sortField      정렬 기준
 * @param sortDirection  정렬 방향. 값이 같으면 storeId 내림차순으로 한 번 더 정렬한다
 * @param page           0부터 시작하는 페이지 번호
 * @param size           페이지 크기(1~50)
 */
public record StoreListCondition(
	int regionId,
	Integer categoryId,
	Integer specialtyId,
	BigDecimal ratingMin,
	BigDecimal ratingMax,
	Integer minReviews,
	String keyword,
	String keywordPattern,
	StoreAwardType award,
	StoreListSortField sortField,
	StoreListSortDirection sortDirection,
	int page,
	int size) {

	/** SQL {@code LIMIT} 에 넘길 건너뛸 행 수 */
	public long offset() {
		return (long) page * size;
	}

	/** 지역 조건이 필요한지. 전국이면 필요 없다 */
	public boolean hasRegionFilter() {
		return regionId != StoreListDefaults.COUNTRY_REGION_ID;
	}
}
