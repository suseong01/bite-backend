package com.suseong01.bite.domain.store.service;

import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.store.dto.StoreCardResponse;
import com.suseong01.bite.domain.store.dto.StoreRecentViewListResponse;
import com.suseong01.bite.domain.store.dto.StoreRecentViewResponse;
import com.suseong01.bite.domain.store.dto.StoreRecentViewRow;
import com.suseong01.bite.domain.store.mapper.StoreRecentViewMapper;

import lombok.RequiredArgsConstructor;

/**
 * 내가 최근 본 가게 조회. 가게 카드는 한 번에 조립한다(N+1 방지). 기록은 {@link StoreRecentViewWriter}. FUNC-STORE-016
 */
@Service
@RequiredArgsConstructor
public class StoreRecentViewService {

	/** 한국 표준시. DB 벽시계 시각에 +09:00 을 붙일 때 쓴다 */
	private static final ZoneId KST = ZoneId.of("Asia/Seoul");

	private final StoreRecentViewMapper recentViewMapper;
	private final StoreCardService cardService;

	public StoreRecentViewListResponse findRecent(Long memberId) {
		List<StoreRecentViewRow> rows = recentViewMapper.findRecent(memberId, StoreRecentViewWriter.MAX_VIEWS);
		Map<Long, StoreCardResponse> cards = cardService.findCards(rows.stream().map(StoreRecentViewRow::getStoreId)
			.toList());
		// 카드 맵은 순서가 없으므로 최신순인 rows 를 따라간다
		List<StoreRecentViewResponse> items = rows.stream()
			.filter(row -> cards.containsKey(row.getStoreId()))
			.map(row -> StoreRecentViewResponse.of(cards.get(row.getStoreId()),
				row.getViewedAt().atZone(KST).toOffsetDateTime()))
			.toList();
		return new StoreRecentViewListResponse(items);
	}
}
