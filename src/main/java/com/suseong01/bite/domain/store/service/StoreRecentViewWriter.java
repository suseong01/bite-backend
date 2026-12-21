package com.suseong01.bite.domain.store.service;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.suseong01.bite.domain.store.mapper.StoreRecentViewMapper;

import lombok.RequiredArgsConstructor;

/**
 * 최근 본 가게 기록. 같은 가게는 시각만 갱신하고 회원별 최신 20개만 남긴다. FUNC-STORE-008
 * 기록과 정리를 한 트랜잭션으로 묶는다. 실패 처리(상세 응답은 성공)는 호출하는 쪽이 한다.
 */
@Component
@RequiredArgsConstructor
public class StoreRecentViewWriter {

	static final int MAX_VIEWS = 20;

	private final StoreRecentViewMapper recentViewMapper;

	@Transactional
	public void record(Long memberId, Long storeId) {
		recentViewMapper.upsert(memberId, storeId);
		recentViewMapper.deleteOlderThanLatest(memberId, storeId, MAX_VIEWS);
	}
}
