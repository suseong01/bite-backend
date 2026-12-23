package com.suseong01.bite.domain.store.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.suseong01.bite.domain.common.facade.CommonFacade;
import com.suseong01.bite.domain.store.dto.StoreBadgesResponse;
import com.suseong01.bite.domain.store.dto.StoreCardResponse;
import com.suseong01.bite.domain.store.dto.StoreNearbyResponse;
import com.suseong01.bite.domain.store.dto.StoreNearbyRow;
import com.suseong01.bite.domain.store.dto.StoreStatus;
import com.suseong01.bite.domain.store.mapper.StoreMapMapper;
import com.suseong01.bite.global.response.PageResponse;

/**
 * 내 주변 조회의 카드 결합 순서와 페이지 정보. FUNC-STORE-007, AC-STORE-007-02
 */
class StoreNearbyServiceTest {

	private StoreMapMapper mapper;
	private StoreCardService cardService;
	private StoreNearbyService service;

	@BeforeEach
	void setUp() {
		mapper = mock(StoreMapMapper.class);
		cardService = mock(StoreCardService.class);
		service = new StoreNearbyService(new StoreMapValidator(mock(CommonFacade.class)), mapper, cardService);
	}

	private StoreCardResponse card(long storeId) {
		return new StoreCardResponse(storeId, "가게" + storeId, "일식", null, "마포구", "홍대", "서울 마포구", null, null,
			null, 0, StoreStatus.OPEN, new StoreBadgesResponse(null, List.of(), List.of()));
	}

	private PageResponse<StoreNearbyResponse> find(int page, int size) {
		return service.findNearby(new BigDecimal("37.55"), new BigDecimal("126.92"), 1000, null, page, size);
	}

	@Test
	@DisplayName("카드 맵의 순서와 상관없이 거리순을 지키고 distanceM 을 붙인다")
	void keepsDistanceOrder() {
		when(mapper.findNearby(any())).thenReturn(List.of(new StoreNearbyRow(2L, 10), new StoreNearbyRow(1L, 180)));
		when(mapper.countNearby(any())).thenReturn(3L);
		when(cardService.findCards(List.of(2L, 1L))).thenReturn(Map.of(1L, card(1), 2L, card(2)));

		PageResponse<StoreNearbyResponse> response = find(0, 2);

		assertThat(response.items()).extracting(StoreNearbyResponse::storeId).containsExactly(2L, 1L);
		assertThat(response.items()).extracting(StoreNearbyResponse::distanceM).containsExactly(10, 180);
		assertThat(response.totalCount()).isEqualTo(3);
		assertThat(response.hasNext()).isTrue();
	}

	@Test
	@DisplayName("주변에 가게가 없으면 빈 목록")
	void empty() {
		when(mapper.findNearby(any())).thenReturn(List.of());
		when(cardService.findCards(List.of())).thenReturn(Map.of());

		PageResponse<StoreNearbyResponse> response = find(0, 20);

		assertThat(response.items()).isEmpty();
		assertThat(response.totalCount()).isZero();
		assertThat(response.hasNext()).isFalse();
	}
}
