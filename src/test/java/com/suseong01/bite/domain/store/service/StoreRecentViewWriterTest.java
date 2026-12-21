package com.suseong01.bite.domain.store.service;

import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import com.suseong01.bite.domain.store.mapper.StoreRecentViewMapper;

/**
 * 최근 본 가게 기록: 먼저 넣거나 갱신하고, 그다음 20개만 남긴다. FUNC-STORE-008, AC-STORE-008-05
 */
class StoreRecentViewWriterTest {

	@Test
	@DisplayName("기록한 뒤에 20개만 남기도록 정리하고, 방금 본 가게를 정리 기준에 넘긴다")
	void recordsThenTrimsToTwenty() {
		StoreRecentViewMapper mapper = mock(StoreRecentViewMapper.class);

		new StoreRecentViewWriter(mapper).record(7L, 1024L);

		InOrder order = inOrder(mapper);
		order.verify(mapper).upsert(7L, 1024L);
		order.verify(mapper).deleteOlderThanLatest(7L, 1024L, 20);
	}
}
