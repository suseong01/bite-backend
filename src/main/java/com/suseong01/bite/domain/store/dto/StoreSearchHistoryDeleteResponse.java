package com.suseong01.bite.domain.store.dto;

/**
 * 최근 검색어 전체 삭제 결과. FUNC-STORE-016, API-STORE-012
 *
 * @param deletedCount 지운 기록 수. 원래 없었으면 0
 */
public record StoreSearchHistoryDeleteResponse(int deletedCount) {
}
