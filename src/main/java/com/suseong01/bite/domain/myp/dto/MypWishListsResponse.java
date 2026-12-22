package com.suseong01.bite.domain.myp.dto;

import java.util.List;

/**
 * 내 저장 목록 조회 응답 data. API-MYP-014
 *
 * @param totalWishCount "전체 저장" 카드의 개수. 내가 저장(wish)한 가게 전체 수(실제 목록이 아니다)
 * @param items          내 저장 목록. 없으면 []
 */
public record MypWishListsResponse(long totalWishCount, List<MypWishListSummaryResponse> items) {
}
