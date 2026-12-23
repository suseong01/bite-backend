package com.suseong01.bite.domain.store.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.suseong01.bite.domain.store.dto.StoreBadgesResponse;
import com.suseong01.bite.domain.store.dto.StoreCardResponse;
import com.suseong01.bite.domain.store.dto.StoreRecentViewResponse;
import com.suseong01.bite.domain.store.dto.StoreRecentViewRow;
import com.suseong01.bite.domain.store.dto.StoreStatus;
import com.suseong01.bite.domain.store.mapper.StoreRecentViewMapper;

/**
 * 최근 본 가게 조회의 카드 결합 순서와 시각. FUNC-STORE-016
 */
class StoreRecentViewServiceTest {

	private StoreRecentViewMapper mapper;
	private StoreCardService cardService;
	private StoreRecentViewService service;

	@BeforeEach
	void setUp() {
		mapper = mock(StoreRecentViewMapper.class);
		cardService = mock(StoreCardService.class);
		service = new StoreRecentViewService(mapper, cardService);
	}

	private StoreCardResponse card(long storeId, StoreStatus status) {
		return new StoreCardResponse(storeId, "가게" + storeId, "분식", null, "종로구", null, "서울 종로구", null, null, null,
			0, status, new StoreBadgesResponse(null, List.of(), List.of()));
	}

	@Test
	@DisplayName("최신순을 지키고 폐업 가게도 남기며 viewedAt 에 +09:00 을 붙인다")
	void keepsOrder() {
		when(mapper.findRecent(1L, 20)).thenReturn(List.of(
			new StoreRecentViewRow(2L, LocalDateTime.of(2026, 12, 10, 13, 40, 12)),
			new StoreRecentViewRow(1L, LocalDateTime.of(2026, 12, 8, 9, 15))));
		when(cardService.findCards(List.of(2L, 1L)))
			.thenReturn(Map.of(1L, card(1, StoreStatus.CLOSED), 2L, card(2, StoreStatus.OPEN)));

		List<StoreRecentViewResponse> items = service.findRecent(1L).items();

		assertThat(items).extracting(StoreRecentViewResponse::storeId).containsExactly(2L, 1L);
		assertThat(items).extracting(StoreRecentViewResponse::status)
			.containsExactly(StoreStatus.OPEN, StoreStatus.CLOSED);
		assertThat(items.get(0).viewedAt()).isEqualTo(OffsetDateTime.parse("2026-12-10T13:40:12+09:00"));
	}

	@Test
	@DisplayName("기록이 없으면 빈 목록")
	void empty() {
		when(mapper.findRecent(1L, 20)).thenReturn(List.of());
		when(cardService.findCards(List.of())).thenReturn(Map.of());

		assertThat(service.findRecent(1L).items()).isEmpty();
	}
}
