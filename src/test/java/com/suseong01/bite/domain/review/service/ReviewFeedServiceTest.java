package com.suseong01.bite.domain.review.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.suseong01.bite.domain.common.facade.CommonFacade;
import com.suseong01.bite.domain.common.facade.CommonStorageFacade;
import com.suseong01.bite.domain.review.dto.ReviewFeedItem;
import com.suseong01.bite.domain.review.dto.ReviewListRow;
import com.suseong01.bite.domain.review.dto.ReviewLiveResponse;
import com.suseong01.bite.domain.review.dto.ReviewMenuRow;
import com.suseong01.bite.domain.review.mapper.ReviewListMapper;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalErrorCode;
import com.suseong01.bite.global.response.PageResponse;

/**
 * 전체 피드·실시간 띠 서비스. 입력 검증, 회원 표시, lastId. FUNC-REVIEW-006, FUNC-REVIEW-008
 */
class ReviewFeedServiceTest {

	private static final long ME = 7L;

	private CommonFacade commonFacade;
	private ReviewListMapper mapper;
	private ReviewFeedService service;

	@BeforeEach
	void setUp() {
		commonFacade = mock(CommonFacade.class);
		mapper = mock(ReviewListMapper.class);
		ReviewCardAssembler assembler = new ReviewCardAssembler(mapper, mock(CommonStorageFacade.class));
		service = new ReviewFeedService(commonFacade, new ReviewListValidator(), mapper, assembler);
	}

	private ReviewListRow row(long reviewId, long memberId) {
		return ReviewListRow.builder()
			.reviewId(reviewId).rating(new BigDecimal("4.5")).content("국물이 진하다")
			.createdAt(LocalDateTime.of(2026, 12, 6, 16, 10, 2))
			.memberId(memberId).nickname("회원" + memberId)
			.storeId(1024L).storeName("멘야하나비 홍대점")
			.build();
	}

	private void assertInvalidInput(Runnable action) {
		assertThatThrownBy(action::run).isInstanceOfSatisfying(BusinessException.class,
			e -> assertThat(e.getErrorCode()).isEqualTo(GlobalErrorCode.INVALID_INPUT));
	}

	@Test
	@DisplayName("FOLLOWING 은 내 ID 를 팔로워 조건으로 넘긴다")
	void followingScope() {
		when(mapper.findFeed(null, ME, 0, 20)).thenReturn(List.of());

		assertThat(service.feed(ME, "FOLLOWING", null, null, null).items()).isEmpty();
		verify(mapper).countFeed(null, ME);
	}

	@Test
	@DisplayName("비회원의 FOLLOWING 은 UNAUTHORIZED (AC-FOLLOW-004-01), 모르는 scope 는 INVALID_INPUT")
	void invalidScope() {
		assertThatThrownBy(() -> service.feed(null, "FOLLOWING", null, null, null))
			.isInstanceOfSatisfying(BusinessException.class,
				e -> assertThat(e.getErrorCode()).isEqualTo(GlobalErrorCode.UNAUTHORIZED));
		assertInvalidInput(() -> service.feed(ME, "ALL", null, null, null));
		verifyNoInteractions(mapper);
	}

	@Test
	@DisplayName("회원이면 bookmarked·mine 을 채우고 메뉴를 리뷰별로 붙인다")
	void feedForMember() {
		when(mapper.findFeed(null, null, 0, 20)).thenReturn(List.of(row(2, ME), row(1, 12)));
		when(mapper.countFeed(null, null)).thenReturn(2L);
		when(mapper.findMenus(anyList())).thenReturn(List.of(ReviewMenuRow.builder().reviewId(1L).menuName("교자")
			.build()));
		when(mapper.findBookmarkedReviewIds(ME, List.of(2L, 1L))).thenReturn(List.of(1L));

		PageResponse<ReviewFeedItem> result = service.feed(ME, null, null, null, null);

		assertThat(result.items()).extracting(ReviewFeedItem::reviewId).containsExactly(2L, 1L);
		assertThat(result.items()).extracting(ReviewFeedItem::mine).containsExactly(true, false);
		assertThat(result.items()).extracting(ReviewFeedItem::bookmarked).containsExactly(false, true);
		assertThat(result.items().get(1).menus()).containsExactly("교자");
		assertThat(result.totalCount()).isEqualTo(2);
	}

	@Test
	@DisplayName("비회원은 북마크를 조회하지 않고 모두 false 다 (AC-006-03)")
	void feedForGuest() {
		when(mapper.findFeed(null, null, 0, 20)).thenReturn(List.of(row(1, 12)));

		ReviewFeedItem item = service.feed(null, null, null, null, null).items().get(0);

		assertThat(item.bookmarked()).isFalse();
		assertThat(item.mine()).isFalse();
		verify(mapper, never()).findBookmarkedReviewIds(anyLong(), anyList());
	}

	@Test
	@DisplayName("기본 카테고리가 아닌 categoryId 와 범위 밖 page·size 는 INVALID_INPUT (AC-006-04)")
	void feedInvalidInput() {
		when(commonFacade.isBaseCategory(99)).thenReturn(false);

		assertInvalidInput(() -> service.feed(null, null, 99, null, null));
		assertInvalidInput(() -> service.feed(null, null, null, -1, null));
		assertInvalidInput(() -> service.feed(null, null, null, null, 51));
		verifyNoInteractions(mapper);
	}

	@Test
	@DisplayName("실시간 띠의 lastId 는 가장 큰 리뷰 ID 다")
	void liveLastId() {
		when(mapper.findLive(900L, 20)).thenReturn(List.of(row(903, 12), row(901, 12)));

		ReviewLiveResponse result = service.live(900L, null);

		assertThat(result.items()).extracting(item -> item.reviewId()).containsExactly(903L, 901L);
		assertThat(result.lastId()).isEqualTo(903L);
	}

	@Test
	@DisplayName("새 리뷰가 없으면 lastId 는 요청한 after, 첫 호출이면 null 이다 (AC-008-02)")
	void liveEmpty() {
		when(mapper.findLive(any(), any(int.class))).thenReturn(List.of());

		assertThat(service.live(901L, null).lastId()).isEqualTo(901L);
		assertThat(service.live(null, null).lastId()).isNull();
		assertThat(service.live(901L, null).items()).isEmpty();
		verify(mapper, never()).findMenus(anyList());
	}

	@Test
	@DisplayName("limit 은 1~20, after 는 1 이상 (AC-008-04)")
	void liveInvalidInput() {
		assertInvalidInput(() -> service.live(null, 21));
		assertInvalidInput(() -> service.live(null, 0));
		assertInvalidInput(() -> service.live(0L, null));
		verifyNoInteractions(mapper);
	}
}
