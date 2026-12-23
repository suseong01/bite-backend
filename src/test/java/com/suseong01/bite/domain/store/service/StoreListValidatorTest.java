package com.suseong01.bite.domain.store.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.suseong01.bite.domain.common.facade.CommonFacade;
import com.suseong01.bite.domain.store.dto.StoreAwardType;
import com.suseong01.bite.domain.store.dto.StoreListCondition;
import com.suseong01.bite.domain.store.dto.StoreListSortDirection;
import com.suseong01.bite.domain.store.dto.StoreListSortField;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.ErrorCode;
import com.suseong01.bite.global.exception.GlobalErrorCode;

/**
 * 가게 목록 요청의 필터·정렬·페이지 검증. FUNC-STORE-004, AC-STORE-004-04
 */
class StoreListValidatorTest {

	private CommonFacade commonFacade;
	private StoreListValidator validator;

	@BeforeEach
	void setUp() {
		commonFacade = mock(CommonFacade.class);
		// 전국 1, 서울 10 / 기본 카테고리 3(일식), 특화 21(라멘, 일식 하위)
		when(commonFacade.existsRegion(1)).thenReturn(true);
		when(commonFacade.existsRegion(10)).thenReturn(true);
		when(commonFacade.isBaseCategory(3)).thenReturn(true);
		when(commonFacade.isSpecialtyCategory(21)).thenReturn(true);
		when(commonFacade.isSpecialtyOf(21, 3)).thenReturn(true);
		validator = new StoreListValidator(commonFacade);
	}

	private StoreListCondition validate(Integer regionId, Integer categoryId, Integer specialtyId,
		String ratingMin, String ratingMax, Integer minReviews, String keyword, String award,
		String sort, Integer page, Integer size) {
		return validator.validate(regionId, categoryId, specialtyId, decimal(ratingMin), decimal(ratingMax),
			minReviews, keyword, award, sort, page, size);
	}

	private StoreListCondition validateSort(String sort) {
		return validate(null, null, null, null, null, null, null, null, sort, null, null);
	}

	private BigDecimal decimal(String value) {
		return value == null ? null : new BigDecimal(value);
	}

	private void assertError(Runnable action, ErrorCode expected) {
		assertThatThrownBy(action::run).isInstanceOfSatisfying(BusinessException.class,
			e -> assertThat(e.getErrorCode()).isEqualTo(expected));
	}

	@Test
	@DisplayName("아무것도 안 보내면 전국·가중 평점 내림차순·0페이지·20개다")
	void defaults() {
		StoreListCondition condition = validate(null, null, null, null, null, null, null, null, null, null, null);

		assertThat(condition.regionId()).isEqualTo(1);
		assertThat(condition.hasRegionFilter()).isFalse();
		assertThat(condition.sortField()).isEqualTo(StoreListSortField.WEIGHTED_SCORE);
		assertThat(condition.sortDirection()).isEqualTo(StoreListSortDirection.DESC);
		assertThat(condition.page()).isZero();
		assertThat(condition.size()).isEqualTo(20);
		assertThat(condition.keyword()).isNull();
		assertThat(condition.award()).isNull();
	}

	@Test
	@DisplayName("모든 필터를 정상 값으로 보내면 조건에 그대로 담긴다")
	void allFilters() {
		StoreListCondition condition = validate(10, 3, 21, "4.0", "5.0", 3, "  멘야  ", "MICHELIN",
			"reviewCount,asc", 2, 10);

		assertThat(condition.regionId()).isEqualTo(10);
		assertThat(condition.hasRegionFilter()).isTrue();
		assertThat(condition.categoryId()).isEqualTo(3);
		assertThat(condition.specialtyId()).isEqualTo(21);
		assertThat(condition.ratingMin()).isEqualByComparingTo("4.0");
		assertThat(condition.ratingMax()).isEqualByComparingTo("5.0");
		assertThat(condition.minReviews()).isEqualTo(3);
		assertThat(condition.keyword()).isEqualTo("멘야");
		assertThat(condition.award()).isEqualTo(StoreAwardType.MICHELIN);
		assertThat(condition.sortField()).isEqualTo(StoreListSortField.REVIEW_COUNT);
		assertThat(condition.sortDirection()).isEqualTo(StoreListSortDirection.ASC);
		assertThat(condition.offset()).isEqualTo(20L);
	}

	@Test
	@DisplayName("정렬 필드 3개와 방향 생략(desc)·대소문자 무시를 허용한다")
	void sortVariants() {
		assertThat(validateSort("reviewCount").sortField()).isEqualTo(StoreListSortField.REVIEW_COUNT);
		assertThat(validateSort("reviewCount").sortDirection()).isEqualTo(StoreListSortDirection.DESC);
		assertThat(validateSort("createdAt,ASC").sortField()).isEqualTo(StoreListSortField.CREATED_AT);
		assertThat(validateSort("createdAt,ASC").sortDirection()).isEqualTo(StoreListSortDirection.ASC);
		assertThat(validateSort(" ").sortField()).isEqualTo(StoreListSortField.WEIGHTED_SCORE);
	}

	@ParameterizedTest
	@ValueSource(strings = {"name", "rawAvg", "weightedscore", "weightedScore,up", "weightedScore,asc,desc",
		"id; DROP"})
	@DisplayName("허용하지 않는 정렬 필드·방향은 INVALID_SORT")
	void invalidSort(String sort) {
		assertError(() -> validateSort(sort), GlobalErrorCode.INVALID_SORT);
	}

	@Test
	@DisplayName("size 51·0, page 음수는 INVALID_INPUT")
	void invalidPaging() {
		assertError(() -> validate(null, null, null, null, null, null, null, null, null, null, 51),
			GlobalErrorCode.INVALID_INPUT);
		assertError(() -> validate(null, null, null, null, null, null, null, null, null, null, 0),
			GlobalErrorCode.INVALID_INPUT);
		assertError(() -> validate(null, null, null, null, null, null, null, null, null, -1, null),
			GlobalErrorCode.INVALID_INPUT);
	}

	@ParameterizedTest
	@ValueSource(strings = {"0.9", "5.1", "4.55", "0", "-1"})
	@DisplayName("평점이 1.0~5.0 밖이거나 0.1 단위가 아니면 INVALID_INPUT")
	void invalidRating(String rating) {
		assertError(() -> validate(null, null, null, rating, null, null, null, null, null, null, null),
			GlobalErrorCode.INVALID_INPUT);
		assertError(() -> validate(null, null, null, null, rating, null, null, null, null, null, null),
			GlobalErrorCode.INVALID_INPUT);
	}

	@Test
	@DisplayName("4.00 처럼 뒤에 0 이 붙은 평점은 허용하고, ratingMin 이 ratingMax 보다 크면 INVALID_INPUT")
	void ratingBounds() {
		assertThat(validate(null, null, null, "4.00", null, null, null, null, null, null, null).ratingMin())
			.isEqualByComparingTo("4.0");
		assertError(() -> validate(null, null, null, "4.5", "4.0", null, null, null, null, null, null),
			GlobalErrorCode.INVALID_INPUT);
	}

	@Test
	@DisplayName("minReviews 음수는 INVALID_INPUT, 0 은 허용")
	void minReviews() {
		assertThat(validate(null, null, null, null, null, 0, null, null, null, null, null).minReviews()).isZero();
		assertError(() -> validate(null, null, null, null, null, -1, null, null, null, null, null),
			GlobalErrorCode.INVALID_INPUT);
	}

	@Test
	@DisplayName("keyword 는 trim 후 1~100자. 빈 값·공백·101자는 INVALID_INPUT, 100자는 허용")
	void keywordLength() {
		assertThat(validate(null, null, null, null, null, null, "a".repeat(100), null, null, null, null).keyword())
			.hasSize(100);
		assertError(() -> validate(null, null, null, null, null, null, "", null, null, null, null),
			GlobalErrorCode.INVALID_INPUT);
		assertError(() -> validate(null, null, null, null, null, null, "   ", null, null, null, null),
			GlobalErrorCode.INVALID_INPUT);
		assertError(() -> validate(null, null, null, null, null, null, "a".repeat(101), null, null, null, null),
			GlobalErrorCode.INVALID_INPUT);
	}

	@Test
	@DisplayName("keyword 의 !, %, _ 는 LIKE 용으로 이스케이프한 값이 따로 담긴다")
	void keywordPatternEscaped() {
		StoreListCondition condition = validate(null, null, null, null, null, null, "50%_!", null, null, null, null);

		assertThat(condition.keyword()).isEqualTo("50%_!");
		assertThat(condition.keywordPattern()).isEqualTo("50!%!_!!");
	}

	@Test
	@DisplayName("없는 지역·카테고리는 INVALID_INPUT")
	void unknownRegionOrCategory() {
		assertError(() -> validate(999, null, null, null, null, null, null, null, null, null, null),
			GlobalErrorCode.INVALID_INPUT);
		// 특화 카테고리 ID 를 categoryId 로 보내면 기본 카테고리가 아니라서 거절
		assertError(() -> validate(null, 21, null, null, null, null, null, null, null, null, null),
			GlobalErrorCode.INVALID_INPUT);
		assertError(() -> validate(null, 999, null, null, null, null, null, null, null, null, null),
			GlobalErrorCode.INVALID_INPUT);
	}

	@Test
	@DisplayName("specialtyId 는 특화 카테고리여야 하고, categoryId 와 함께 오면 그 하위여야 한다")
	void specialtyRules() {
		// 혼자 오면 특화 카테고리이기만 하면 된다
		assertThat(validate(null, null, 21, null, null, null, null, null, null, null, null).specialtyId())
			.isEqualTo(21);
		assertError(() -> validate(null, null, 3, null, null, null, null, null, null, null, null),
			GlobalErrorCode.INVALID_INPUT);
		// 다른 기본 카테고리(2) 아래가 아니면 거절
		when(commonFacade.isBaseCategory(2)).thenReturn(true);
		assertError(() -> validate(null, 2, 21, null, null, null, null, null, null, null, null),
			GlobalErrorCode.INVALID_INPUT);
	}

	@Test
	@DisplayName("없는 award 값은 INVALID_INPUT")
	void invalidAward() {
		assertError(() -> validate(null, null, null, null, null, null, null, "OSCAR", null, null, null),
			GlobalErrorCode.INVALID_INPUT);
		assertThat(validate(null, null, null, null, null, null, null, "BLUE_RIBBON", null, null, null).award())
			.isEqualTo(StoreAwardType.BLUE_RIBBON);
	}
}
