package com.suseong01.bite.domain.store.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.suseong01.bite.domain.store.dto.StoreSearchHistoryResponse;
import com.suseong01.bite.domain.store.dto.StoreSearchHistoryRow;
import com.suseong01.bite.domain.store.exception.StoreErrorCode;
import com.suseong01.bite.domain.store.mapper.StoreSearchHistoryMapper;
import com.suseong01.bite.global.exception.BusinessException;

/**
 * 최근 검색어 조회·삭제. FUNC-STORE-016, AC-STORE-016-03
 */
class StoreSearchHistoryServiceTest {

	private StoreSearchHistoryMapper mapper;
	private StoreSearchHistoryService service;

	@BeforeEach
	void setUp() {
		mapper = mock(StoreSearchHistoryMapper.class);
		service = new StoreSearchHistoryService(mapper);
	}

	@Test
	@DisplayName("최대 10개를 읽고 시각에 +09:00 을 붙인다")
	void findRecent() {
		when(mapper.findRecent(1L, 10))
			.thenReturn(List.of(new StoreSearchHistoryRow(41L, "라멘", LocalDateTime.of(2026, 12, 10, 13, 20))));

		assertThat(service.findRecent(1L).items()).containsExactly(new StoreSearchHistoryResponse.Item(41L, "라멘",
			OffsetDateTime.parse("2026-12-10T13:20:00+09:00")));
	}

	@Test
	@DisplayName("기록이 없으면 빈 목록")
	void findRecentEmpty() {
		when(mapper.findRecent(1L, 10)).thenReturn(List.of());

		assertThat(service.findRecent(1L).items()).isEmpty();
	}

	@Test
	@DisplayName("지운 행이 없으면 HISTORY_NOT_FOUND, 있으면 성공")
	void delete() {
		when(mapper.deleteByIdAndMember(41L, 1L)).thenReturn(1);

		service.delete(1L, 41L);

		assertThatThrownBy(() -> service.delete(2L, 41L))
			.isInstanceOfSatisfying(BusinessException.class,
				e -> assertThat(e.getErrorCode()).isEqualTo(StoreErrorCode.HISTORY_NOT_FOUND));
	}

	@Test
	@DisplayName("전체 삭제는 지운 수를 돌려주고 0 이어도 성공")
	void deleteAll() {
		when(mapper.deleteAllByMember(1L)).thenReturn(7);

		assertThat(service.deleteAll(1L).deletedCount()).isEqualTo(7);
		assertThat(service.deleteAll(2L).deletedCount()).isZero();
	}
}
