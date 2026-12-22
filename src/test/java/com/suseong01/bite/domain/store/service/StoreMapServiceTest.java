package com.suseong01.bite.domain.store.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.LongStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.suseong01.bite.domain.common.facade.CommonFacade;
import com.suseong01.bite.domain.store.dto.StoreMapResponse;
import com.suseong01.bite.domain.store.dto.StoreMapRow;
import com.suseong01.bite.domain.store.mapper.StoreMapMapper;

/**
 * 지도 범위 조회의 잘림 판정과 응답 변환. FUNC-STORE-006, AC-STORE-006-02
 */
class StoreMapServiceTest {

	private StoreMapMapper mapper;
	private StoreMapService service;

	@BeforeEach
	void setUp() {
		mapper = mock(StoreMapMapper.class);
		service = new StoreMapService(new StoreMapValidator(mock(CommonFacade.class)), mapper);
	}

	private void rows(int count) {
		List<StoreMapRow> rows = LongStream.rangeClosed(1, count)
			.mapToObj(id -> new StoreMapRow(id, "가게" + id, new BigDecimal("37.5500000"),
				new BigDecimal("126.9500000"), 3, null, false))
			.toList();
		when(mapper.findInBounds(any())).thenReturn(rows);
	}

	private StoreMapResponse find(int limit) {
		return service.findInBounds(new BigDecimal("37.5"), new BigDecimal("126.9"), new BigDecimal("37.6"),
			new BigDecimal("127"), null, limit);
	}

	@Test
	@DisplayName("limit 보다 많으면 limit 개만 주고 truncated 가 true")
	void truncated() {
		rows(3);

		StoreMapResponse response = find(2);

		assertThat(response.truncated()).isTrue();
		assertThat(response.items()).extracting(StoreMapResponse.Item::storeId).containsExactly(1L, 2L);
	}

	@Test
	@DisplayName("limit 개 이하면 truncated 가 false")
	void notTruncated() {
		rows(2);

		StoreMapResponse response = find(2);

		assertThat(response.truncated()).isFalse();
		assertThat(response.items()).hasSize(2);
	}

	@Test
	@DisplayName("가게가 없으면 빈 목록")
	void empty() {
		rows(0);

		assertThat(find(200).items()).isEmpty();
	}
}
