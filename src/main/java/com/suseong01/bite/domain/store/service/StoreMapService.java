package com.suseong01.bite.domain.store.service;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.store.dto.StoreMapCondition;
import com.suseong01.bite.domain.store.dto.StoreMapResponse;
import com.suseong01.bite.domain.store.dto.StoreMapRow;
import com.suseong01.bite.domain.store.mapper.StoreMapMapper;
import com.suseong01.bite.global.exception.BusinessException;

import lombok.RequiredArgsConstructor;

/**
 * 지도 범위 조회. 페이징 대신 limit 개까지만 주고 잘렸는지 알려 준다. FUNC-STORE-006
 */
@Service
@RequiredArgsConstructor
public class StoreMapService {

	private final StoreMapValidator validator;
	private final StoreMapMapper storeMapMapper;

	/** @throws BusinessException 입력 오류는 {@code INVALID_INPUT} */
	public StoreMapResponse findInBounds(BigDecimal swLat, BigDecimal swLng, BigDecimal neLat, BigDecimal neLng,
		Integer categoryId, Integer limit) {
		StoreMapCondition condition = validator.validateMap(swLat, swLng, neLat, neLng, categoryId, limit);
		List<StoreMapRow> rows = storeMapMapper.findInBounds(condition);
		boolean truncated = rows.size() > condition.limit();
		List<StoreMapResponse.Item> items = rows.stream().limit(condition.limit()).map(this::toItem).toList();
		return new StoreMapResponse(items, truncated);
	}

	private StoreMapResponse.Item toItem(StoreMapRow row) {
		return new StoreMapResponse.Item(row.getStoreId(), row.getName(), row.getLat(), row.getLng(),
			row.getCategoryId(), row.getWeightedScore(), row.isRankBadge());
	}
}
