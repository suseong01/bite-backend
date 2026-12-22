package com.suseong01.bite.domain.store.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.store.dto.StoreCardResponse;
import com.suseong01.bite.domain.store.dto.StoreNearbyCondition;
import com.suseong01.bite.domain.store.dto.StoreNearbyResponse;
import com.suseong01.bite.domain.store.dto.StoreNearbyRow;
import com.suseong01.bite.domain.store.mapper.StoreMapMapper;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.response.PageResponse;

import lombok.RequiredArgsConstructor;

/**
 * 내 주변 조회. 거리순 가게 ID 를 한 페이지 읽고 가게 카드를 한 번에 조립한다(N+1 방지). FUNC-STORE-007
 * 요청 좌표는 저장하거나 로그에 남기지 않는다.
 */
@Service
@RequiredArgsConstructor
public class StoreNearbyService {

	private final StoreMapValidator validator;
	private final StoreMapMapper storeMapMapper;
	private final StoreCardService cardService;

	/** @throws BusinessException 입력 오류는 {@code INVALID_INPUT} */
	public PageResponse<StoreNearbyResponse> findNearby(BigDecimal lat, BigDecimal lng, Integer radius,
		Integer categoryId, Integer page, Integer size) {
		StoreNearbyCondition condition = validator.validateNearby(lat, lng, radius, categoryId, page, size);
		List<StoreNearbyRow> rows = storeMapMapper.findNearby(condition);
		long totalCount = storeMapMapper.countNearby(condition);
		Map<Long, StoreCardResponse> cards = cardService.findCards(rows.stream().map(StoreNearbyRow::getStoreId)
			.toList());
		// 카드 맵은 순서가 없으므로 거리순인 rows 를 따라간다
		List<StoreNearbyResponse> items = rows.stream()
			.filter(row -> cards.containsKey(row.getStoreId()))
			.map(row -> StoreNearbyResponse.of(cards.get(row.getStoreId()), row.getDistanceM()))
			.toList();
		return PageResponse.of(items, condition.page(), condition.size(), totalCount);
	}
}
