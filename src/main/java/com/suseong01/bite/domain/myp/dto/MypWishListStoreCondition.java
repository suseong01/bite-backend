package com.suseong01.bite.domain.myp.dto;

/**
 * 검증을 마친 목록 상세 조회 조건. FUNC-MYP-012
 *
 * @param categoryId 기본 카테고리 필터. 없으면 null
 * @param keyword    가게 이름 검색어(앞뒤 공백 제거). 없으면 null
 * @param page       0부터
 * @param size       1~50
 */
public record MypWishListStoreCondition(Integer categoryId, String keyword, int page, int size) {

	public long offset() {
		return (long) page * size;
	}

}
