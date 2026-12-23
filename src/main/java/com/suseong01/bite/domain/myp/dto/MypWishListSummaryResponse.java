package com.suseong01.bite.domain.myp.dto;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * 내 저장 목록 조회의 목록 카드 한 장. {@link MypWishListResponse} 에 대표 사진을 더한다. API-MYP-014
 *
 * @param thumbnails 대표 사진 전체 URL, 최대 4장. 없으면 []
 */
public record MypWishListSummaryResponse(
	Long listId,
	String name,
	String memo,
	long storeCount,
	List<String> thumbnails,
	OffsetDateTime createdAt,
	OffsetDateTime updatedAt) {
}
