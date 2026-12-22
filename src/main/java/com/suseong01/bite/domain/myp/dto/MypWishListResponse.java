package com.suseong01.bite.domain.myp.dto;

import java.time.OffsetDateTime;

/**
 * 저장 목록 한 건. 목록 만들기·이름·메모 수정의 응답 data. API-MYP-013, API-MYP-016
 *
 * @param listId     목록 ID
 * @param name       목록 이름
 * @param memo       목록 메모. 없으면 null
 * @param storeCount 담긴 가게 수
 * @param createdAt  만든 시각(+09:00)
 * @param updatedAt  수정 시각(+09:00)
 */
public record MypWishListResponse(
	Long listId,
	String name,
	String memo,
	long storeCount,
	OffsetDateTime createdAt,
	OffsetDateTime updatedAt) {
}
