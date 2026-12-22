package com.suseong01.bite.domain.store.service;

import java.time.ZoneId;
import java.util.List;

import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.store.dto.StoreSearchHistoryDeleteResponse;
import com.suseong01.bite.domain.store.dto.StoreSearchHistoryResponse;
import com.suseong01.bite.domain.store.dto.StoreSearchHistoryRow;
import com.suseong01.bite.domain.store.exception.StoreErrorCode;
import com.suseong01.bite.domain.store.mapper.StoreSearchHistoryMapper;
import com.suseong01.bite.global.exception.BusinessException;

import lombok.RequiredArgsConstructor;

/**
 * 내 최근 검색어 조회·삭제. 모든 쿼리에 로그인 회원 조건을 건다. 저장은 {@link StoreSearchHistoryWriter}. FUNC-STORE-016
 */
@Service
@RequiredArgsConstructor
public class StoreSearchHistoryService {

	/** 한국 표준시. DB 벽시계 시각에 +09:00 을 붙일 때 쓴다 */
	private static final ZoneId KST = ZoneId.of("Asia/Seoul");

	private final StoreSearchHistoryMapper searchHistoryMapper;

	public StoreSearchHistoryResponse findRecent(Long memberId) {
		List<StoreSearchHistoryResponse.Item> items = searchHistoryMapper
			.findRecent(memberId, StoreSearchHistoryWriter.MAX_HISTORY)
			.stream()
			.map(this::toItem)
			.toList();
		return new StoreSearchHistoryResponse(items);
	}

	/** @throws BusinessException 없는 기록이거나 남의 기록이면 {@code HISTORY_NOT_FOUND}(존재를 숨긴다) */
	public void delete(Long memberId, Long historyId) {
		if (searchHistoryMapper.deleteByIdAndMember(historyId, memberId) == 0) {
			throw new BusinessException(StoreErrorCode.HISTORY_NOT_FOUND);
		}
	}

	/** 기록이 없어도 성공이다 */
	public StoreSearchHistoryDeleteResponse deleteAll(Long memberId) {
		return new StoreSearchHistoryDeleteResponse(searchHistoryMapper.deleteAllByMember(memberId));
	}

	private StoreSearchHistoryResponse.Item toItem(StoreSearchHistoryRow row) {
		return new StoreSearchHistoryResponse.Item(row.getHistoryId(), row.getKeyword(),
			row.getSearchedAt().atZone(KST).toOffsetDateTime());
	}
}
