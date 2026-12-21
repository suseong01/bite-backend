package com.suseong01.bite.domain.store.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.store.dto.StoreSuggestionCondition;
import com.suseong01.bite.domain.store.dto.StoreSuggestionResponse;
import com.suseong01.bite.domain.store.mapper.StoreListMapper;

import lombok.RequiredArgsConstructor;

/**
 * 검색창 가게 이름 미리보기. 쿼리 한 번이며 최근 검색어를 저장하지 않는다. FUNC-STORE-005
 */
@Service
@RequiredArgsConstructor
public class StoreSuggestionService {

	private final StoreSuggestionValidator validator;
	private final StoreListMapper storeListMapper;

	public StoreSuggestionResponse suggest(String keyword, Integer limit) {
		StoreSuggestionCondition condition = validator.validate(keyword, limit);
		List<StoreSuggestionResponse.Item> items = storeListMapper
			.suggest(condition.keywordPattern(), condition.limit()).stream()
			.map(row -> new StoreSuggestionResponse.Item(row.getStoreId(), row.getName(), row.getCategoryName(),
				row.getRegionName()))
			.toList();
		return new StoreSuggestionResponse(items);
	}
}
