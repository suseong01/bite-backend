package com.suseong01.bite.domain.award.service;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.suseong01.bite.domain.award.dto.AwardSelectionResponse;
import com.suseong01.bite.domain.award.dto.AwardSelectionRow;
import com.suseong01.bite.domain.award.mapper.AwardMapper;
import com.suseong01.bite.domain.common.facade.CommonFacade;
import com.suseong01.bite.domain.store.dto.StoreBadgesResponse;
import com.suseong01.bite.domain.store.dto.StoreCardResponse;
import com.suseong01.bite.domain.store.dto.StoreStatus;
import com.suseong01.bite.domain.store.facade.StoreFacade;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.response.PageResponse;

/**
 * BITE 100 조회의 입력 검증·기본값·응답 조립. FUNC-AWARD-002, AC-AWARD-002-03·04
 */
class AwardQueryServiceTest {

	private AwardMapper mapper;
	private StoreFacade storeFacade;
	private AwardQueryService service;

	@BeforeEach
	void setUp() {
		mapper = mock(AwardMapper.class);
		storeFacade = mock(StoreFacade.class);
		CommonFacade commonFacade = mock(CommonFacade.class);
		when(commonFacade.existsRegion(1)).thenReturn(true);
		when(commonFacade.isBaseCategory(3)).thenReturn(true);
		service = new AwardQueryService(mapper, storeFacade, commonFacade);
	}

	@Test
	@DisplayName("지역·분야·페이지를 주지 않으면 전국·전체의 첫 20개를 가게 카드와 함께 돌려준다")
	void selectionsWithDefaults() {
		AwardSelectionRow row = new AwardSelectionRow();
		row.setStoreId(10L);
		row.setConsecutiveYears(2);
		row.setSelectedAt(LocalDateTime.of(2027, 1, 2, 4, 0, 0));
		StoreCardResponse card = new StoreCardResponse(10L, "가게", "일식", null, "마포구", null, null, null, null, null, 0,
			StoreStatus.CLOSED, new StoreBadgesResponse(null, List.of(), List.of()));
		when(mapper.findSelections(2026, 1, 0, 20, 0L)).thenReturn(List.of(row));
		when(mapper.countSelections(2026, 1, 0)).thenReturn(21L);
		when(storeFacade.findCards(List.of(10L))).thenReturn(Map.of(10L, card));

		PageResponse<AwardSelectionResponse> response = service.selections(2026, null, null, null, null);

		assertThat(response.totalCount()).isEqualTo(21);
		assertThat(response.hasNext()).isTrue();
		assertThat(response.items()).singleElement().satisfies(item -> {
			assertThat(item.consecutiveYears()).isEqualTo(2);
			assertThat(item.selectedAt()).hasToString("2027-01-02T04:00+09:00");
			assertThat(item.store()).isEqualTo(card);
		});
	}

	@Test
	@DisplayName("year 누락·4자리 아님, 없는 지역·분야, 페이지 범위 오류는 INVALID_INPUT")
	void rejectsInvalidInput() {
		invalid(() -> service.selections(null, null, null, null, null));
		invalid(() -> service.selections(26, null, null, null, null));
		invalid(() -> service.selections(2026, 999, null, null, null));
		invalid(() -> service.selections(2026, null, 999, null, null));
		invalid(() -> service.selections(2026, null, null, -1, null));
		invalid(() -> service.selections(2026, null, null, null, 0));
		invalid(() -> service.selections(2026, null, null, null, 51));
		invalid(() -> service.groups(null, null, null));
		invalid(() -> service.groups(2026, 999, null));
		invalid(() -> service.groups(2026, null, 999));
	}

	@Test
	@DisplayName("카드는 지역·분야를 주지 않으면 거르지 않는다")
	void groupsWithoutFilter() {
		when(mapper.findGroups(anyInt(), org.mockito.ArgumentMatchers.isNull(),
			org.mockito.ArgumentMatchers.isNull())).thenReturn(List.of());

		assertThat(service.groups(2026, null, null).items()).isEmpty();
		verify(mapper).findGroups(2026, null, null);
	}

	private void invalid(org.assertj.core.api.ThrowableAssert.ThrowingCallable call) {
		assertThatThrownBy(call).isInstanceOf(BusinessException.class)
			.extracting(e -> ((BusinessException)e).getErrorCode().getCode())
			.isEqualTo("INVALID_INPUT");
	}
}
