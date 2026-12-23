package com.suseong01.bite.domain.store.dto;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * 내 최근 검색어 목록. FUNC-STORE-016, API-STORE-010
 *
 * @param items 최신순 최대 10개. 없으면 빈 목록
 */
public record StoreSearchHistoryResponse(List<Item> items) {

	/** @param searchedAt 마지막 검색 시각(+09:00) */
	public record Item(Long historyId, String keyword, OffsetDateTime searchedAt) {
	}
}
