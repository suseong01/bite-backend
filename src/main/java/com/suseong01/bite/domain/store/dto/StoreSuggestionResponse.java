package com.suseong01.bite.domain.store.dto;

import java.util.List;

/**
 * 검색어 미리보기 응답. 결과가 없으면 items 는 []. FUNC-STORE-005, API-STORE-002
 */
public record StoreSuggestionResponse(List<Item> items) {

	/** 미리보기 한 건 {@code {storeId, name, categoryName, regionName, areaName}} */
	public record Item(Long storeId, String name, String categoryName, String regionName,
		String areaName) {
	}
}
