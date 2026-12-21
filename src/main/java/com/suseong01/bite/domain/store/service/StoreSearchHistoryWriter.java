package com.suseong01.bite.domain.store.service;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.suseong01.bite.domain.store.mapper.StoreSearchHistoryMapper;

import lombok.RequiredArgsConstructor;

/**
 * 최근 검색어 저장. 같은 검색어는 시각만 갱신하고 회원별 최신 10개만 남긴다. FUNC-STORE-004
 * 저장과 정리를 한 트랜잭션으로 묶는다. 실패 처리(목록 응답은 성공)는 호출하는 쪽이 한다.
 */
@Component
@RequiredArgsConstructor
public class StoreSearchHistoryWriter {

	static final int MAX_HISTORY = 10;

	private final StoreSearchHistoryMapper searchHistoryMapper;

	@Transactional
	public void save(Long memberId, String keyword) {
		searchHistoryMapper.upsert(memberId, keyword);
		searchHistoryMapper.deleteOlderThanLatest(memberId, MAX_HISTORY);
	}
}
