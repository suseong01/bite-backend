package com.suseong01.bite.domain.myp.dto;

import com.suseong01.bite.global.response.PageResponse;

/**
 * 저장 목록 상세 응답 data. API-MYP-015
 *
 * @param listId     목록 ID
 * @param name       목록 이름
 * @param memo       목록 메모. 없으면 null
 * @param storeCount 목록에 담긴 전체 가게 수. categoryId·keyword 와 관계없다
 * @param stores     담긴 가게 한 페이지(필터 적용)
 */
public record MypWishListDetailResponse(
	Long listId,
	String name,
	String memo,
	long storeCount,
	PageResponse<MypWishListStoreResponse> stores) {
}
