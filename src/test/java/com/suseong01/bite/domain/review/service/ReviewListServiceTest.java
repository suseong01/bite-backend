package com.suseong01.bite.domain.review.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.suseong01.bite.domain.common.facade.CommonStorageFacade;
import com.suseong01.bite.domain.review.dto.ReviewExpertRow;
import com.suseong01.bite.domain.review.dto.ReviewListItem;
import com.suseong01.bite.domain.review.dto.ReviewListPhotoRow;
import com.suseong01.bite.domain.review.dto.ReviewListRow;
import com.suseong01.bite.domain.review.dto.ReviewListSortDirection;
import com.suseong01.bite.domain.review.dto.ReviewListSortField;
import com.suseong01.bite.domain.review.dto.ReviewMenuRow;
import com.suseong01.bite.domain.review.exception.ReviewErrorCode;
import com.suseong01.bite.domain.review.mapper.ReviewListMapper;
import com.suseong01.bite.domain.store.dto.StoreLocation;
import com.suseong01.bite.domain.store.dto.StoreStatus;
import com.suseong01.bite.domain.store.facade.StoreFacade;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.ErrorCode;
import com.suseong01.bite.global.exception.GlobalErrorCode;
import com.suseong01.bite.global.response.PageResponse;

/**
 * 가게별 리뷰 목록 서비스. 가게 확인·검증 순서, 비회원/회원 표시, 부가 정보 조립, 쿼리 호출 횟수. FUNC-REVIEW-005
 * 매퍼·facade 는 mock 이고 검증기는 실제 객체다. SQL 결과는 ReviewListMapperTest 가 맡는다.
 */
class ReviewListServiceTest {

	private static final long STORE_ID = 1024L;
	private static final long ME = 7L;
	private static final long OTHER = 12L;

	private StoreFacade storeFacade;
	private ReviewListMapper mapper;
	private ReviewListService service;

	@BeforeEach
	void setUp() {
		storeFacade = mock(StoreFacade.class);
		mapper = mock(ReviewListMapper.class);
		CommonStorageFacade storageFacade = mock(CommonStorageFacade.class);
		when(storageFacade.toUrl(any())).thenAnswer(inv -> "https://cdn.bite.example/" + inv.getArgument(0));
		storeIs(StoreStatus.OPEN);
		service = new ReviewListService(storeFacade, new ReviewListValidator(), mapper,
			new ReviewCardAssembler(mapper, storageFacade));
	}

	private void storeIs(StoreStatus status) {
		when(storeFacade.findLocation(STORE_ID))
			.thenReturn(Optional.of(StoreLocation.builder().status(status).build()));
	}

	private ReviewListRow row(long reviewId, long memberId, String weight) {
		return ReviewListRow.builder()
			.reviewId(reviewId).rating(new BigDecimal("4.5")).content("국물이 진하다")
			.createdAt(LocalDateTime.of(2026, 12, 6, 16, 10, 2))
			.memberId(memberId).nickname("회원" + memberId).profileImageKey(null)
			.storeId(STORE_ID).storeName("멘야하나비 홍대점")
			.weight(weight == null ? null : new BigDecimal(weight)).build();
	}

	private void pageIs(long total, ReviewListRow... rows) {
		when(mapper.findPage(eq(STORE_ID), any(), any(), anyLong(), anyInt())).thenReturn(List.of(rows));
		when(mapper.countByStore(STORE_ID)).thenReturn(total);
	}

	private void assertError(Runnable action, ErrorCode expected) {
		assertThatThrownBy(action::run).isInstanceOfSatisfying(BusinessException.class,
			e -> assertThat(e.getErrorCode()).isEqualTo(expected));
	}

	private void assertNothingQueried() {
		verify(mapper, never()).findPage(any(), any(), any(), anyLong(), anyInt());
		verify(mapper, never()).countByStore(any());
	}

	@Test
	@DisplayName("없는 가게는 STORE_NOT_FOUND 이고 아무것도 조회하지 않는다 (AC-005-05)")
	void storeNotFound() {
		when(storeFacade.findLocation(STORE_ID)).thenReturn(Optional.empty());

		assertError(() -> service.list(null, STORE_ID, null, null, null), ReviewErrorCode.STORE_NOT_FOUND);
		assertNothingQueried();
	}

	@Test
	@DisplayName("폐업 가게도 기존 리뷰를 조회한다 (AC-005-04)")
	void closedStoreStillListed() {
		storeIs(StoreStatus.CLOSED);
		pageIs(1, row(880L, OTHER, "2.150"));

		PageResponse<ReviewListItem> response = service.list(null, STORE_ID, null, null, null);

		assertThat(response.items()).hasSize(1);
		assertThat(response.totalCount()).isEqualTo(1);
	}

	@Test
	@DisplayName("허용하지 않는 sort 는 INVALID_SORT 이고 조회하지 않는다 (AC-005-05)")
	void invalidSort() {
		assertError(() -> service.list(null, STORE_ID, "likes,desc", null, null), GlobalErrorCode.INVALID_SORT);
		assertNothingQueried();
	}

	@Test
	@DisplayName("page·size 범위 오류는 INVALID_INPUT 이고 조회하지 않는다")
	void invalidPaging() {
		assertError(() -> service.list(null, STORE_ID, null, -1, null), GlobalErrorCode.INVALID_INPUT);
		assertError(() -> service.list(null, STORE_ID, null, null, 51), GlobalErrorCode.INVALID_INPUT);
		assertNothingQueried();
	}

	@Test
	@DisplayName("가게 확인이 입력 검증보다 먼저다(없는 가게 + 잘못된 sort 면 STORE_NOT_FOUND)")
	void storeCheckBeforeValidation() {
		when(storeFacade.findLocation(STORE_ID)).thenReturn(Optional.empty());

		assertError(() -> service.list(null, STORE_ID, "likes,desc", null, null), ReviewErrorCode.STORE_NOT_FOUND);
	}

	@Test
	@DisplayName("sort·page·size 를 안 보내면 최신순·0페이지·20개로 조회한다")
	void defaultsPassedToMapper() {
		pageIs(0);

		service.list(null, STORE_ID, null, null, null);

		verify(mapper).findPage(STORE_ID, ReviewListSortField.CREATED_AT, ReviewListSortDirection.DESC, 0L, 20);
	}

	@Test
	@DisplayName("보낸 sort·page·size 는 offset 으로 바뀌어 매퍼에 전달된다")
	void customPassedToMapper() {
		pageIs(0);

		service.list(null, STORE_ID, "weight,asc", 2, 10);

		verify(mapper).findPage(STORE_ID, ReviewListSortField.WEIGHT, ReviewListSortDirection.ASC, 20L, 10);
	}

	@Test
	@DisplayName("리뷰가 없으면 빈 목록이고 메뉴·사진·전문 분야·북마크 쿼리를 부르지 않는다")
	void emptyPage() {
		pageIs(0);

		PageResponse<ReviewListItem> response = service.list(ME, STORE_ID, null, null, null);

		assertThat(response.items()).isEmpty();
		assertThat(response.totalCount()).isZero();
		assertThat(response.hasNext()).isFalse();
		verify(mapper, never()).findMenus(anyList());
		verify(mapper, never()).findPhotos(anyList());
		verify(mapper, never()).findExperts(anyList());
		verify(mapper, never()).findBookmarkedReviewIds(anyLong(), anyList());
	}

	@Test
	@DisplayName("전체 건수가 현재 페이지보다 많으면 hasNext 이다")
	void hasNext() {
		pageIs(45, row(880L, OTHER, null));

		assertThat(service.list(null, STORE_ID, null, 0, 20).hasNext()).isTrue();
		assertThat(service.list(null, STORE_ID, null, 2, 20).hasNext()).isFalse();
		assertThat(service.list(null, STORE_ID, null, 0, 20).totalCount()).isEqualTo(45);
	}

	@Test
	@DisplayName("비회원은 bookmarked·mine 이 모두 false 이고 북마크 쿼리를 부르지 않는다 (AC-005-03)")
	void anonymous() {
		pageIs(2, row(880L, OTHER, "2.150"), row(881L, ME, null));

		List<ReviewListItem> items = service.list(null, STORE_ID, null, null, null).items();

		assertThat(items).extracting(ReviewListItem::bookmarked).containsExactly(false, false);
		assertThat(items).extracting(ReviewListItem::mine).containsExactly(false, false);
		verify(mapper, never()).findBookmarkedReviewIds(anyLong(), anyList());
	}

	@Test
	@DisplayName("로그인하면 내가 쓴 리뷰는 mine, 내가 북마크한 리뷰는 bookmarked 이다")
	void loggedIn() {
		pageIs(3, row(880L, OTHER, null), row(881L, ME, null), row(882L, OTHER, null));
		when(mapper.findBookmarkedReviewIds(eq(ME), anyList())).thenReturn(List.of(880L, 881L));

		List<ReviewListItem> items = service.list(ME, STORE_ID, null, null, null).items();

		assertThat(items).extracting(ReviewListItem::bookmarked).containsExactly(true, true, false);
		assertThat(items).extracting(ReviewListItem::mine).containsExactly(false, true, false);
	}

	@Test
	@DisplayName("메뉴·사진·전문 분야·반영도를 리뷰에 맞게 붙이고 없으면 빈 목록이다")
	void assemblesCards() {
		pageIs(2, row(880L, OTHER, "2.150"), row(881L, ME, null));
		when(mapper.findMenus(anyList())).thenReturn(List.of(
			ReviewMenuRow.builder().reviewId(880L).menuName("토리파이탄").build(),
			ReviewMenuRow.builder().reviewId(880L).menuName("교자").build()));
		when(mapper.findPhotos(anyList())).thenReturn(List.of(
			ReviewListPhotoRow.builder().reviewId(880L).photoId(7001L).imageKey("reviews/a.jpg").sortOrder(1).build(),
			ReviewListPhotoRow.builder().reviewId(880L).photoId(7002L).imageKey("reviews/b.png").sortOrder(2).build()));
		when(mapper.findExperts(anyList())).thenReturn(List.of(
			ReviewExpertRow.builder().memberId(OTHER).categoryName("일식").build(),
			ReviewExpertRow.builder().memberId(OTHER).categoryName("카페").build()));

		List<ReviewListItem> items = service.list(null, STORE_ID, null, null, null).items();

		ReviewListItem first = items.get(0);
		assertThat(first.reviewId()).isEqualTo(880L);
		assertThat(first.menus()).containsExactly("토리파이탄", "교자");
		assertThat(first.photos()).extracting(p -> p.photoId()).containsExactly(7001L, 7002L);
		assertThat(first.photos().get(0).url()).isEqualTo("https://cdn.bite.example/reviews/a.jpg");
		assertThat(first.photos()).extracting(p -> p.sortOrder()).containsExactly(1, 2);
		assertThat(first.reviewer().expertCategories()).containsExactly("일식", "카페");
		assertThat(first.reviewer().nickname()).isEqualTo("회원12");
		assertThat(first.reviewer().profileImageUrl()).isNull();
		assertThat(first.store().name()).isEqualTo("멘야하나비 홍대점");
		assertThat(first.weight()).isEqualByComparingTo("2.150");
		assertThat(first.createdAt().toString()).isEqualTo("2026-12-06T16:10:02+09:00");

		// 부가 정보가 없는 리뷰는 빈 목록, 반영도 배치 전이면 null
		ReviewListItem second = items.get(1);
		assertThat(second.menus()).isEmpty();
		assertThat(second.photos()).isEmpty();
		assertThat(second.reviewer().expertCategories()).isEmpty();
		assertThat(second.weight()).isNull();
	}

	@Test
	@DisplayName("프로필 사진 키가 있으면 URL 로 바꿔 내려준다")
	void profileImageUrl() {
		ReviewListRow withProfile = ReviewListRow.builder()
			.reviewId(880L).rating(new BigDecimal("4.0")).content("맛있다")
			.createdAt(LocalDateTime.of(2026, 12, 6, 16, 10, 2))
			.memberId(OTHER).nickname("면요정").profileImageKey("profiles/12/a9b8.jpg")
			.storeId(STORE_ID).storeName("멘야하나비 홍대점").build();
		pageIs(1, withProfile);

		ReviewListItem item = service.list(null, STORE_ID, null, null, null).items().get(0);

		assertThat(item.reviewer().profileImageUrl()).isEqualTo("https://cdn.bite.example/profiles/12/a9b8.jpg");
	}

	@Test
	@DisplayName("리뷰가 여러 건이어도 부가 정보 쿼리는 한 번씩만 부르고 리뷰어는 중복 없이 넘긴다 (N+1 방지)")
	void extraQueriesCalledOnce() {
		// 같은 회원(OTHER)이 쓴 리뷰가 두 건이어도 전문 분야는 한 번에, 회원 ID 는 중복 없이
		pageIs(3, row(880L, OTHER, null), row(881L, ME, null), row(882L, OTHER, null));

		service.list(ME, STORE_ID, null, null, null);

		verify(mapper, times(1)).findMenus(List.of(880L, 881L, 882L));
		verify(mapper, times(1)).findPhotos(List.of(880L, 881L, 882L));
		verify(mapper, times(1)).findExperts(List.of(OTHER, ME));
		verify(mapper, times(1)).findBookmarkedReviewIds(ME, List.of(880L, 881L, 882L));
	}
}
