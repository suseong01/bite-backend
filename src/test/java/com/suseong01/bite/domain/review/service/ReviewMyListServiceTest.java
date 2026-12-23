package com.suseong01.bite.domain.review.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.suseong01.bite.domain.common.facade.CommonFacade;
import com.suseong01.bite.domain.common.facade.CommonStorageFacade;
import com.suseong01.bite.domain.review.dto.ReviewListSortDirection;
import com.suseong01.bite.domain.review.dto.ReviewListSortField;
import com.suseong01.bite.domain.review.dto.ReviewMyItem;
import com.suseong01.bite.domain.review.dto.ReviewMyListCondition;
import com.suseong01.bite.domain.review.dto.ReviewMyRow;
import com.suseong01.bite.domain.review.dto.ReviewStatus;
import com.suseong01.bite.domain.review.mapper.ReviewListMapper;
import com.suseong01.bite.domain.store.dto.StoreStatus;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.ErrorCode;
import com.suseong01.bite.global.exception.GlobalErrorCode;

/**
 * 내 리뷰 목록의 입력 검증과 카드 조립. FUNC-REVIEW-009
 */
class ReviewMyListServiceTest {

	private static final long ME = 7L;

	/** UTC 로는 2026년이지만 한국 시간으로는 2027년인 순간 */
	private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-31T16:00:00Z"), ZoneOffset.UTC);

	private CommonFacade commonFacade;
	private ReviewListMapper mapper;
	private ReviewMyListValidator validator;
	private ReviewMyListService service;

	@BeforeEach
	void setUp() {
		commonFacade = mock(CommonFacade.class);
		mapper = mock(ReviewListMapper.class);
		validator = new ReviewMyListValidator(new ReviewListValidator(), CLOCK);
		ReviewCardAssembler assembler = new ReviewCardAssembler(mapper, mock(CommonStorageFacade.class));
		service = new ReviewMyListService(commonFacade, validator, mapper, assembler);
	}

	private void assertError(Runnable action, ErrorCode expected) {
		assertThatThrownBy(action::run).isInstanceOfSatisfying(BusinessException.class,
			e -> assertThat(e.getErrorCode()).isEqualTo(expected));
	}

	private ReviewMyListCondition validate(Integer year, String min, String max, String sort) {
		return validator.validate(ME, year, null, min == null ? null : new BigDecimal(min),
			max == null ? null : new BigDecimal(max), sort, null, null);
	}

	@Test
	@DisplayName("필터가 없으면 최신순 첫 페이지다")
	void defaults() {
		ReviewMyListCondition condition = validate(null, null, null, null);

		assertThat(condition.memberId()).isEqualTo(ME);
		assertThat(condition.createdFrom()).isNull();
		assertThat(condition.createdTo()).isNull();
		assertThat(condition.sortField()).isEqualTo(ReviewListSortField.CREATED_AT);
		assertThat(condition.sortDirection()).isEqualTo(ReviewListSortDirection.DESC);
		assertThat(condition.size()).isEqualTo(20);
	}

	@Test
	@DisplayName("연도는 한국 시간 기준으로 올해까지이고 그 해 전체 구간이 된다")
	void year() {
		ReviewMyListCondition condition = validate(2027, null, null, "rating,asc");

		assertThat(condition.createdFrom()).isEqualTo(LocalDateTime.of(2027, 1, 1, 0, 0));
		assertThat(condition.createdTo()).isEqualTo(LocalDateTime.of(2028, 1, 1, 0, 0));
		assertThat(condition.sortField()).isEqualTo(ReviewListSortField.RATING);
		assertError(() -> validate(2028, null, null, null), GlobalErrorCode.INVALID_INPUT);
		assertError(() -> validate(1999, null, null, null), GlobalErrorCode.INVALID_INPUT);
	}

	@Test
	@DisplayName("별점은 1.0~5.0, 0.1 단위이고 하한이 상한보다 크면 안 된다 (AC-009-04)")
	void rating() {
		assertThat(validate(null, "3.5", "3.5", null).ratingMin()).isEqualByComparingTo("3.5");
		assertError(() -> validate(null, "4.0", "3.0", null), GlobalErrorCode.INVALID_INPUT);
		assertError(() -> validate(null, "0.9", null, null), GlobalErrorCode.INVALID_INPUT);
		assertError(() -> validate(null, null, "5.1", null), GlobalErrorCode.INVALID_INPUT);
		assertError(() -> validate(null, "3.55", null, null), GlobalErrorCode.INVALID_INPUT);
	}

	@Test
	@DisplayName("반영도 정렬을 포함해 허용하지 않는 sort 는 INVALID_SORT")
	void sort() {
		assertError(() -> validate(null, null, null, "weight,desc"), GlobalErrorCode.INVALID_SORT);
		assertError(() -> validate(null, null, null, "name"), GlobalErrorCode.INVALID_SORT);
	}

	@Test
	@DisplayName("기본 카테고리가 아니면 조회하지 않고 INVALID_INPUT")
	void category() {
		assertError(() -> service.list(ME, null, 99, null, null, null, null, null), GlobalErrorCode.INVALID_INPUT);
		verifyNoInteractions(mapper);
	}

	@Test
	@DisplayName("카드에 status 와 가게의 지도 연동 필드를 담는다")
	void item() {
		when(mapper.findMine(any())).thenReturn(List.of(ReviewMyRow.builder()
			.reviewId(880L).rating(new BigDecimal("3.8")).content("국물이 진하다")
			.createdAt(LocalDateTime.of(2026, 12, 10, 14, 20))
			.memberId(ME).nickname("라멘러버").storeId(1024L).storeName("멘야하나비 홍대점")
			.jibunAddress("서울특별시 마포구 서교동 1").roadAddress("서울특별시 마포구 와우산로 1")
			.status(ReviewStatus.HIDDEN).categoryName("일식").regionName("마포구").storeStatus(StoreStatus.OPEN)
			.lat(new BigDecimal("37.5563120")).lng(new BigDecimal("126.9236410"))
			.build()));
		when(mapper.countMine(any())).thenReturn(1L);
		when(commonFacade.findAreaName("서울특별시 마포구 서교동 1", "서울특별시 마포구 와우산로 1")).thenReturn("홍대");

		ReviewMyItem item = service.list(ME, null, null, null, null, null, null, null).items().get(0);

		assertThat(item.status()).isEqualTo(ReviewStatus.HIDDEN);
		assertThat(item.createdAt().toString()).isEqualTo("2026-12-10T14:20+09:00");
		assertThat(item.store()).isEqualTo(new ReviewMyItem.Store(1024L, "멘야하나비 홍대점", "일식", "마포구",
			"홍대", StoreStatus.OPEN, new BigDecimal("37.5563120"), new BigDecimal("126.9236410")));
	}
}
