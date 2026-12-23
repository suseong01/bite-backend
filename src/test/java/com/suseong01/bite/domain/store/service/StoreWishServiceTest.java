package com.suseong01.bite.domain.store.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.dao.DuplicateKeyException;

import com.suseong01.bite.domain.common.facade.CommonFacade;
import com.suseong01.bite.domain.store.dto.StoreListSortDirection;
import com.suseong01.bite.domain.store.dto.StoreLocation;
import com.suseong01.bite.domain.store.dto.StoreStatus;
import com.suseong01.bite.domain.store.dto.StoreWishInsertRow;
import com.suseong01.bite.domain.store.dto.StoreWishListRow;
import com.suseong01.bite.domain.store.dto.StoreWishSortField;
import com.suseong01.bite.domain.store.mapper.StoreMapper;
import com.suseong01.bite.domain.store.mapper.StoreWishMapper;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.security.MemberSanctionChecker;

/**
 * 가고 싶은 곳의 업무 규칙. FUNC-MYP-001~004
 */
class StoreWishServiceTest {

	private static final long ME = 7L;

	private StoreWishMapper wishMapper;
	private StoreMapper storeMapper;
	private MemberSanctionChecker sanctionChecker;
	private StoreWishService service;

	@BeforeEach
	void setUp() {
		wishMapper = mock(StoreWishMapper.class);
		storeMapper = mock(StoreMapper.class);
		sanctionChecker = mock(MemberSanctionChecker.class);
		service = new StoreWishService(wishMapper, storeMapper, mock(StoreCardService.class),
			mock(CommonFacade.class), sanctionChecker);
	}

	private void storeIs(StoreStatus status) {
		when(storeMapper.findLocation(1L)).thenReturn(StoreLocation.builder().status(status).build());
	}

	private void assertCode(Runnable action, String code) {
		assertThatThrownBy(action::run).isInstanceOfSatisfying(BusinessException.class,
			e -> assertThat(e.getErrorCode().name()).isEqualTo(code));
	}

	@Test
	@DisplayName("제재 중, 없는 가게, 폐업 가게는 저장하지 않는다 (AC-MYP-001-03·05)")
	void rejected() {
		assertCode(() -> service.create(ME, 1L, null), "STORE_NOT_FOUND");
		storeIs(StoreStatus.CLOSED);
		assertCode(() -> service.create(ME, 1L, null), "STORE_CLOSED");
		when(sanctionChecker.isSanctioned(ME)).thenReturn(true);
		assertCode(() -> service.create(ME, 1L, null), "MEMBER_SANCTIONED");
		verify(wishMapper, never()).insert(any());
	}

	@Test
	@DisplayName("휴업 가게는 저장되고, 메모는 공백을 지워 빈 값이면 null 이다 (AC-MYP-001-01·04)")
	void normalizesReason() {
		storeIs(StoreStatus.SUSPENDED);
		service.create(ME, 1L, "   ");
		verify(wishMapper).insert(argThat((StoreWishInsertRow row) -> row.getReason() == null));

		assertCode(() -> service.create(ME, 1L, "가".repeat(201)), "INVALID_INPUT");
		assertCode(() -> service.create(ME, null, null), "INVALID_INPUT");
	}

	@Test
	@DisplayName("UNIQUE 위반이면 빈 값을 돌려준다 (AC-MYP-001-02)")
	void duplicate() {
		storeIs(StoreStatus.OPEN);
		org.mockito.Mockito.doThrow(new DuplicateKeyException("dup")).when(wishMapper).insert(any());

		assertThat(service.create(ME, 1L, null)).isEmpty();
	}

	@ParameterizedTest
	@ValueSource(strings = {"name", "createdAt,up", "createdAt,asc,x"})
	@DisplayName("허용하지 않는 정렬은 INVALID_SORT 다 (AC-MYP-003-05)")
	void invalidSort(String sort) {
		assertCode(() -> service.findPage(ME, null, null, sort, null, null), "INVALID_SORT");
	}

	@Test
	@DisplayName("page·size 범위와 BASE 가 아닌 categoryId 는 INVALID_INPUT 이다")
	void invalidListInput() {
		assertCode(() -> service.findPage(ME, null, null, null, -1, null), "INVALID_INPUT");
		assertCode(() -> service.findPage(ME, null, null, null, null, 51), "INVALID_INPUT");
		assertCode(() -> service.findPage(ME, 99, null, null, null, null), "INVALID_INPUT");
		assertCode(() -> service.findPins(ME, 99), "INVALID_INPUT");
	}

	@Test
	@DisplayName("목록 항목에 가게 좌표를 위도·경도 그대로 담는다 (AC-MYP-003-08)")
	void listCoordinates() {
		when(wishMapper.findPage(ME, null, null, StoreWishSortField.CREATED_AT, StoreListSortDirection.DESC, 0L, 20))
			.thenReturn(List.of(new StoreWishListRow(55L, 1L, null, LocalDateTime.of(2026, 12, 1, 12, 0),
				new BigDecimal("37.5563000"), new BigDecimal("126.9236000"))));

		assertThat(service.findPage(ME, null, null, null, null, null).items()).singleElement().satisfies(item -> {
			assertThat(item.lat()).isEqualByComparingTo("37.5563");
			assertThat(item.lng()).isEqualByComparingTo("126.9236");
		});
	}

	@Test
	@DisplayName("keyword 는 앞뒤 공백을 지우고 빈 값이면 검색하지 않는다 (AC-MYP-003-07)")
	void normalizesKeyword() {
		service.findPage(ME, null, "  라멘 ", null, null, null);
		service.findPage(ME, null, "   ", null, 1, null);

		verify(wishMapper).findPage(ME, null, "라멘", StoreWishSortField.CREATED_AT, StoreListSortDirection.DESC, 0L,
			20);
		verify(wishMapper).count(ME, null, "라멘");
		verify(wishMapper).findPage(ME, null, null, StoreWishSortField.CREATED_AT, StoreListSortDirection.DESC, 20L,
			20);
		verify(wishMapper).count(ME, null, null);
	}

	@Test
	@DisplayName("keyword 는 50자까지이고 넘으면 INVALID_INPUT 이다 (AC-MYP-003-05)")
	void keywordTooLong() {
		service.findPage(ME, null, "가".repeat(50), null, null, null);
		assertCode(() -> service.findPage(ME, null, "가".repeat(51), null, null, null), "INVALID_INPUT");
	}
}
