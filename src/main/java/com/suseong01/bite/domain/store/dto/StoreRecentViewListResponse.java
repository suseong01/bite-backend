package com.suseong01.bite.domain.store.dto;

import java.util.List;

/**
 * 내가 최근 본 가게 목록. FUNC-STORE-016, API-STORE-013
 *
 * @param items 최신순 최대 20개. 없으면 빈 목록
 */
public record StoreRecentViewListResponse(List<StoreRecentViewResponse> items) {
}
