package com.suseong01.bite.domain.myp.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.suseong01.bite.domain.common.facade.CommonFacade;
import com.suseong01.bite.domain.store.dto.StoreImageSource;
import com.suseong01.bite.domain.common.facade.CommonStorageFacade;
import com.suseong01.bite.domain.myp.dto.MypStoreStatus;
import com.suseong01.bite.domain.myp.dto.MypWishListDetailResponse;
import com.suseong01.bite.domain.myp.dto.MypWishListRow;
import com.suseong01.bite.domain.myp.dto.MypWishListStoreRow;
import com.suseong01.bite.domain.myp.exception.MypErrorCode;
import com.suseong01.bite.domain.myp.mapper.MypWishListMapper;
import com.suseong01.bite.domain.myp.mapper.MypWishListStoreMapper;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.ErrorCode;
import com.suseong01.bite.global.exception.GlobalErrorCode;
import com.suseong01.bite.global.security.MemberSanctionChecker;

/**
 * 저장 목록 상세·가게 담기·빼기 서비스. wish 없는 가게 담기, 남의 목록 접근, 멱등, 입력 검증. FUNC-MYP-012
 * 매퍼·facade 는 mock 이다. SQL 결과는 MypWishListMapperTest 가 맡는다.
 */
class MypWishListStoreServiceTest {

	private static final long ME = 7L;
	private static final long LIST_ID = 3L;
	private static final long STORE_ID = 1024L;
	private static final long WISH_ID = 55L;
	private static final LocalDateTime ADDED = LocalDateTime.of(2026, 12, 20, 15, 20, 0);

	private MemberSanctionChecker sanctionChecker;
	private MypWishListMapper listMapper;
	private MypWishListStoreMapper storeMapper;
	private MypWishListStoreService service;

	@BeforeEach
	void setUp() {
		sanctionChecker = mock(MemberSanctionChecker.class);
		listMapper = mock(MypWishListMapper.class);
		storeMapper = mock(MypWishListStoreMapper.class);
		CommonStorageFacade storageFacade = mock(CommonStorageFacade.class);
		when(storageFacade.toUrl(any())).thenAnswer(call -> "https://cdn.test/" + call.getArgument(0));
		CommonFacade commonFacade = mock(CommonFacade.class);
		when(commonFacade.findAreaName("서울 마포구 서교동 1", "서울 마포구")).thenReturn("홍대");
		service = new MypWishListStoreService(sanctionChecker, listMapper, storeMapper, storageFacade, commonFacade);
	}

	private void ownList() {
		when(listMapper.findByIdAndMember(LIST_ID, ME)).thenReturn(Optional.of(
			new MypWishListRow(LIST_ID, "주말 브런치", "홍대", 3, ADDED, ADDED)));
	}

	private void assertError(Runnable action, ErrorCode expected) {
		assertThatThrownBy(action::run).isInstanceOfSatisfying(BusinessException.class,
			e -> assertThat(e.getErrorCode()).isEqualTo(expected));
	}

	@Test
	@DisplayName("wish 로 저장하지 않은 가게를 담으면 WISH_NOT_FOUND 이고 담기지 않는다 (AC-MYP-012-04)")
	void addStoreWithoutWish() {
		ownList();
		when(storeMapper.findWishId(ME, STORE_ID)).thenReturn(Optional.empty());

		assertError(() -> service.addStore(ME, LIST_ID, STORE_ID), MypErrorCode.WISH_NOT_FOUND);
		verify(storeMapper, never()).insertItem(anyLong(), anyLong());
	}

	@Test
	@DisplayName("남의 목록에 담으면 WISH_LIST_NOT_FOUND 이고 wish 도 찾아보지 않는다 (AC-MYP-012-03)")
	void addStoreToOthersList() {
		when(listMapper.findByIdAndMember(99L, ME)).thenReturn(Optional.empty());

		assertError(() -> service.addStore(ME, 99L, STORE_ID), MypErrorCode.WISH_LIST_NOT_FOUND);
		verifyNoInteractions(storeMapper);
	}

	@Test
	@DisplayName("저장한 가게를 담는다. 이미 담겨 있어도(INSERT IGNORE 가 0건) 예외 없이 성공이다 (AC-MYP-012-05)")
	void addStoreIsIdempotent() {
		ownList();
		when(storeMapper.findWishId(ME, STORE_ID)).thenReturn(Optional.of(WISH_ID));
		when(storeMapper.insertItem(LIST_ID, WISH_ID)).thenReturn(1, 0);

		service.addStore(ME, LIST_ID, STORE_ID);
		service.addStore(ME, LIST_ID, STORE_ID);

		verify(storeMapper, org.mockito.Mockito.times(2)).insertItem(LIST_ID, WISH_ID);
	}

	@Test
	@DisplayName("제재 중인 회원은 가게를 담을 수 없다")
	void sanctionedCannotAdd() {
		when(sanctionChecker.isSanctioned(ME)).thenReturn(true);

		assertError(() -> service.addStore(ME, LIST_ID, STORE_ID), GlobalErrorCode.MEMBER_SANCTIONED);
		verifyNoInteractions(listMapper, storeMapper);
	}

	@Test
	@DisplayName("가게를 뺀다. 담겨 있지 않아도 성공이고, 남의 목록이면 WISH_LIST_NOT_FOUND")
	void removeStore() {
		ownList();
		when(storeMapper.deleteItem(LIST_ID, ME, STORE_ID)).thenReturn(1, 0);

		service.removeStore(ME, LIST_ID, STORE_ID);
		service.removeStore(ME, LIST_ID, STORE_ID);

		when(listMapper.findByIdAndMember(99L, ME)).thenReturn(Optional.empty());
		assertError(() -> service.removeStore(ME, 99L, STORE_ID), MypErrorCode.WISH_LIST_NOT_FOUND);
	}

	@Test
	@DisplayName("경로의 listId·storeId 가 1 미만이면 INVALID_INPUT")
	void invalidPathIds() {
		assertError(() -> service.addStore(ME, 0L, STORE_ID), GlobalErrorCode.INVALID_INPUT);
		assertError(() -> service.addStore(ME, LIST_ID, -1L), GlobalErrorCode.INVALID_INPUT);
		assertError(() -> service.removeStore(ME, LIST_ID, 0L), GlobalErrorCode.INVALID_INPUT);
		assertError(() -> service.detail(ME, 0L, null, null, null, null), GlobalErrorCode.INVALID_INPUT);
	}

	@Test
	@DisplayName("상세는 기본 page 0·size 20 으로 조회하고 가게 항목에 좌표·평점·썸네일을 채운다 (AC-MYP-012-09)")
	void detailAssembles() {
		ownList();
		MypWishListStoreRow store = new MypWishListStoreRow(STORE_ID, "멘야하나비", "일식", "마포구", "서울 마포구", "서울 마포구 서교동 1",
			new BigDecimal("37.5563000"), new BigDecimal("126.9236000"), new BigDecimal("4.312"), "reviews/1.webp",
			"https://img.test/unused.jpg", MypStoreStatus.OPEN, WISH_ID, "친구 추천", ADDED);
		MypWishListStoreRow noExtras = new MypWishListStoreRow(2L, "폐업집", "한식", "종로구", null, null, null, null, null,
			null, "https://img.test/tour.jpg", MypStoreStatus.CLOSED, 56L, null, ADDED);
		when(storeMapper.findPage(LIST_ID, null, null, 0L, 20)).thenReturn(List.of(store, noExtras));
		when(storeMapper.countFiltered(LIST_ID, null, null)).thenReturn(2L);

		MypWishListDetailResponse response = service.detail(ME, LIST_ID, null, null, null, null);

		assertThat(response.storeCount()).isEqualTo(3);
		assertThat(response.stores().totalCount()).isEqualTo(2);
		assertThat(response.stores().page()).isZero();
		assertThat(response.stores().size()).isEqualTo(20);
		assertThat(response.stores().hasNext()).isFalse();
		assertThat(response.stores().items().get(0).thumbnailUrl()).isEqualTo("https://cdn.test/reviews/1.webp");
		assertThat(response.stores().items().get(0).lat()).isEqualByComparingTo("37.5563");
		assertThat(response.stores().items().get(0).addedAt().getOffset().getTotalSeconds()).isEqualTo(9 * 3600);
		assertThat(response.stores().items().get(0).areaName()).isEqualTo("홍대");
		assertThat(response.stores().items().get(1).areaName()).isNull();
		assertThat(response.stores().items().get(1).lat()).isNull();
		assertThat(response.stores().items().get(0).thumbnailSource()).isEqualTo(StoreImageSource.REVIEW);
		// 리뷰 사진이 없으면 저장된 TourAPI 사진을 쓴다
		assertThat(response.stores().items().get(1).thumbnailUrl()).isEqualTo("https://img.test/tour.jpg");
		assertThat(response.stores().items().get(1).thumbnailSource()).isEqualTo(StoreImageSource.TOUR_API);
		assertThat(response.stores().items().get(1).status()).isEqualTo(MypStoreStatus.CLOSED);
	}

	@Test
	@DisplayName("상세의 keyword 는 앞뒤 공백을 제거하고 빈 값이면 검색하지 않는다. categoryId·page 를 그대로 넘긴다 (AC-MYP-012-07)")
	void detailPassesFilters() {
		ownList();
		when(storeMapper.findPage(anyLong(), any(), any(), anyLong(), anyInt())).thenReturn(List.of());

		service.detail(ME, LIST_ID, 3, "  라멘 ", 2, 10);
		verify(storeMapper).findPage(LIST_ID, 3, "라멘", 20L, 10);
		verify(storeMapper).countFiltered(LIST_ID, 3, "라멘");

		service.detail(ME, LIST_ID, null, "   ", null, null);
		verify(storeMapper).findPage(LIST_ID, null, null, 0L, 20);
	}

	@Test
	@DisplayName("상세의 page·size·categoryId·keyword 범위 오류는 INVALID_INPUT 이고 DB 를 부르지 않는다")
	void detailInvalidInput() {
		assertError(() -> service.detail(ME, LIST_ID, null, null, -1, null), GlobalErrorCode.INVALID_INPUT);
		assertError(() -> service.detail(ME, LIST_ID, null, null, null, 0), GlobalErrorCode.INVALID_INPUT);
		assertError(() -> service.detail(ME, LIST_ID, null, null, null, 51), GlobalErrorCode.INVALID_INPUT);
		assertError(() -> service.detail(ME, LIST_ID, 0, null, null, null), GlobalErrorCode.INVALID_INPUT);
		assertError(() -> service.detail(ME, LIST_ID, null, "a".repeat(51), null, null),
			GlobalErrorCode.INVALID_INPUT);
		verifyNoInteractions(listMapper, storeMapper);
	}

	@Test
	@DisplayName("상세에서 남의 목록이면 WISH_LIST_NOT_FOUND 이고 가게는 조회하지 않는다")
	void detailOthersList() {
		when(listMapper.findByIdAndMember(99L, ME)).thenReturn(Optional.empty());

		assertError(() -> service.detail(ME, 99L, null, null, null, null), MypErrorCode.WISH_LIST_NOT_FOUND);
		verifyNoInteractions(storeMapper);
		verify(listMapper, never()).findAllByMember(eq(ME));
	}

}
