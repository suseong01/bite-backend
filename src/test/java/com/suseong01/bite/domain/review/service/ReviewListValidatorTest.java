package com.suseong01.bite.domain.review.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.suseong01.bite.domain.review.dto.ReviewListCondition;
import com.suseong01.bite.domain.review.dto.ReviewListSortDirection;
import com.suseong01.bite.domain.review.dto.ReviewListSortField;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.ErrorCode;
import com.suseong01.bite.global.exception.GlobalErrorCode;

/**
 * 가게별 리뷰 목록 요청의 sort·page·size 검증. FUNC-REVIEW-005, AC-REVIEW-005-05
 */
class ReviewListValidatorTest {

	private static final long STORE_ID = 1024L;

	private final ReviewListValidator validator = new ReviewListValidator();

	private ReviewListCondition validate(String sort, Integer page, Integer size) {
		return validator.validate(STORE_ID, null, sort, page, size);
	}

	private void assertError(Runnable action, ErrorCode expected) {
		assertThatThrownBy(action::run).isInstanceOfSatisfying(BusinessException.class,
			e -> assertThat(e.getErrorCode()).isEqualTo(expected));
	}

	@Test
	@DisplayName("아무것도 안 보내면 최신순(createdAt,desc)·0페이지·20개다")
	void defaults() {
		ReviewListCondition condition = validate(null, null, null);

		assertThat(condition.sortField()).isEqualTo(ReviewListSortField.CREATED_AT);
		assertThat(condition.sortDirection()).isEqualTo(ReviewListSortDirection.DESC);
		assertThat(condition.page()).isZero();
		assertThat(condition.size()).isEqualTo(20);
	}

	@Test
	@DisplayName("빈 sort 는 기본값으로 본다")
	void blankSort() {
		ReviewListCondition condition = validate("  ", null, null);

		assertThat(condition.sortField()).isEqualTo(ReviewListSortField.CREATED_AT);
		assertThat(condition.sortDirection()).isEqualTo(ReviewListSortDirection.DESC);
	}

	@Test
	@DisplayName("storeId·memberId 는 그대로 조건에 담긴다(비회원이면 memberId null)")
	void keepsIds() {
		assertThat(validator.validate(STORE_ID, 7L, null, null, null).memberId()).isEqualTo(7L);
		assertThat(validator.validate(STORE_ID, null, null, null, null).memberId()).isNull();
		assertThat(validate(null, null, null).storeId()).isEqualTo(STORE_ID);
	}

	@ParameterizedTest
	@ValueSource(strings = {"createdAt,asc", "createdAt,desc", "rating,asc", "rating,desc", "weight,asc", "weight,desc"})
	@DisplayName("허용하는 필드와 방향 조합은 모두 통과한다")
	void allowedSorts(String sort) {
		ReviewListCondition condition = validate(sort, null, null);

		String[] parts = sort.split(",");
		assertThat(condition.sortField()).isEqualTo(ReviewListSortField.fromParam(parts[0]));
		assertThat(condition.sortDirection()).isEqualTo(ReviewListSortDirection.valueOf(parts[1].toUpperCase()));
	}

	@Test
	@DisplayName("방향을 생략하면 desc 이고, 방향은 대소문자와 앞뒤 공백을 가리지 않는다")
	void directionVariants() {
		assertThat(validate("rating", null, null).sortDirection()).isEqualTo(ReviewListSortDirection.DESC);
		assertThat(validate("weight,ASC", null, null).sortDirection()).isEqualTo(ReviewListSortDirection.ASC);
		assertThat(validate("weight, Desc ", null, null).sortDirection()).isEqualTo(ReviewListSortDirection.DESC);
	}

	@ParameterizedTest
	@ValueSource(strings = {"likes,desc", "id,desc", "created_at,desc", "createdat,desc", "CREATEDAT,desc", ",desc",
		"rating;DROP TABLE review,desc", "rating,up", "rating,", "rating,asc,x", ",", "rating desc"})
	@DisplayName("허용하지 않는 필드·방향·형식은 INVALID_SORT")
	void invalidSorts(String sort) {
		assertError(() -> validate(sort, null, null), GlobalErrorCode.INVALID_SORT);
	}

	@ParameterizedTest
	@ValueSource(ints = {0, 1, 5, 100})
	@DisplayName("0 이상의 page 는 그대로 받는다")
	void validPages(int page) {
		assertThat(validate(null, page, null).page()).isEqualTo(page);
	}

	@Test
	@DisplayName("page 가 음수면 INVALID_INPUT")
	void negativePage() {
		assertError(() -> validate(null, -1, null), GlobalErrorCode.INVALID_INPUT);
	}

	@ParameterizedTest
	@ValueSource(ints = {1, 20, 50})
	@DisplayName("size 1~50 은 그대로 받는다")
	void validSizes(int size) {
		assertThat(validate(null, null, size).size()).isEqualTo(size);
	}

	@ParameterizedTest
	@ValueSource(ints = {0, -1, 51, 1000})
	@DisplayName("size 가 1 미만이거나 50 초과면 INVALID_INPUT")
	void invalidSizes(int size) {
		assertError(() -> validate(null, null, size), GlobalErrorCode.INVALID_INPUT);
	}

	@ParameterizedTest
	@ValueSource(longs = {0, -5})
	@DisplayName("storeId 가 0 이하면 INVALID_INPUT")
	void invalidStoreId(long storeId) {
		assertError(() -> validator.validate(storeId, null, null, null, null), GlobalErrorCode.INVALID_INPUT);
	}

	@Test
	@DisplayName("storeId 가 null 이면 INVALID_INPUT")
	void nullStoreId() {
		assertError(() -> validator.validate(null, null, null, null, null), GlobalErrorCode.INVALID_INPUT);
	}

	@Test
	@DisplayName("sort 와 page 가 모두 틀리면 page·size 오류가 먼저다(INVALID_INPUT)")
	void rangeErrorBeforeSortError() {
		assertError(() -> validate("likes,desc", -1, null), GlobalErrorCode.INVALID_INPUT);
	}

	@Test
	@DisplayName("offset 은 page × size 이고 int 범위를 넘어도 넘치지 않는다")
	void offset() {
		assertThat(validate(null, 3, 20).offset()).isEqualTo(60L);
		assertThat(validate(null, 0, 20).offset()).isZero();
		assertThat(validate(null, Integer.MAX_VALUE, 50).offset()).isEqualTo((long) Integer.MAX_VALUE * 50);
	}
}
