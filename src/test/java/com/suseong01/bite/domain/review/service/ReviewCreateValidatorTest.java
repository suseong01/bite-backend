package com.suseong01.bite.domain.review.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.suseong01.bite.domain.review.dto.ReviewCreateInput;
import com.suseong01.bite.domain.review.dto.ReviewCreateRequest;
import com.suseong01.bite.domain.review.dto.ReviewLocation;
import com.suseong01.bite.domain.review.exception.ReviewErrorCode;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.ErrorCode;
import com.suseong01.bite.global.exception.GlobalErrorCode;

/**
 * 리뷰 작성 입력 검증·정규화. FUNC-REVIEW-001, AC-REVIEW-001-05
 */
class ReviewCreateValidatorTest {

	private final ReviewCreateValidator validator = new ReviewCreateValidator();

	private ReviewCreateRequest request(String rating, String content, List<String> menus, List<Long> photoIds,
		ReviewLocation location) {
		return new ReviewCreateRequest(rating == null ? null : new BigDecimal(rating), content, menus, null,
			photoIds, location);
	}

	private ReviewCreateRequest withRating(String rating) {
		return request(rating, "맛있다", List.of(), List.of(), null);
	}

	private void assertError(ReviewCreateRequest request, ErrorCode expected) {
		assertThatThrownBy(() -> validator.validate(request))
			.isInstanceOfSatisfying(BusinessException.class,
				e -> assertThat(e.getErrorCode()).isEqualTo(expected));
	}

	@ParameterizedTest
	@ValueSource(strings = {"1.0", "1", "4.3", "4.30", "5.0", "5"})
	@DisplayName("0.1 단위 1.0~5.0 별점은 통과하고 소수 첫째 자리로 정규화한다")
	void validRating(String rating) {
		ReviewCreateInput input = validator.validate(withRating(rating));

		assertThat(input.rating().scale()).isEqualTo(1);
		assertThat(input.rating()).isEqualByComparingTo(new BigDecimal(rating));
	}

	@ParameterizedTest
	@ValueSource(strings = {"4.35", "0.9", "5.1", "0", "-1", "4.01", "6"})
	@DisplayName("범위 밖이거나 0.1 단위가 아닌 별점은 INVALID_INPUT")
	void invalidRating(String rating) {
		assertError(withRating(rating), GlobalErrorCode.INVALID_INPUT);
	}

	@Test
	@DisplayName("별점이 없으면 INVALID_INPUT")
	void nullRating() {
		assertError(withRating(null), GlobalErrorCode.INVALID_INPUT);
	}

	@Test
	@DisplayName("본문은 앞뒤 공백을 제거하고 1000자까지 허용한다")
	void contentBoundary() {
		String max = "가".repeat(1000);

		ReviewCreateInput input = validator.validate(request("4.0", "  " + max + "  ", null, null, null));

		assertThat(input.content()).isEqualTo(max);
	}

	@Test
	@DisplayName("본문이 1001자이거나 공백뿐이거나 null 이면 INVALID_INPUT")
	void invalidContent() {
		assertError(request("4.0", "가".repeat(1001), null, null, null), GlobalErrorCode.INVALID_INPUT);
		assertError(request("4.0", "   ", null, null, null), GlobalErrorCode.INVALID_INPUT);
		assertError(request("4.0", null, null, null, null), GlobalErrorCode.INVALID_INPUT);
	}

	@Test
	@DisplayName("메뉴는 공백과 중복을 제거하고 입력 순서를 유지한다")
	void menusNormalized() {
		ReviewCreateInput input = validator.validate(
			request("4.0", "맛있다", List.of(" 시오라멘 ", "교자", "시오라멘"), null, null));

		assertThat(input.menus()).containsExactly("시오라멘", "교자");
	}

	@Test
	@DisplayName("메뉴가 없으면 빈 목록이다")
	void menusAbsent() {
		assertThat(validator.validate(request("4.0", "맛있다", null, null, null)).menus()).isEmpty();
	}

	@Test
	@DisplayName("메뉴가 비었거나 51자이거나 중복 제거 후에도 11개면 INVALID_INPUT")
	void invalidMenus() {
		assertError(request("4.0", "맛있다", List.of(" "), null, null), GlobalErrorCode.INVALID_INPUT);
		assertError(request("4.0", "맛있다", List.of("가".repeat(51)), null, null), GlobalErrorCode.INVALID_INPUT);
		List<String> eleven = new ArrayList<>();
		for (int i = 0; i < 11; i++) {
			eleven.add("메뉴" + i);
		}
		assertError(request("4.0", "맛있다", eleven, null, null), GlobalErrorCode.INVALID_INPUT);
	}

	@Test
	@DisplayName("중복을 제거하면 10개 이하가 되는 메뉴는 통과한다")
	void menusTenAfterDedupe() {
		List<String> menus = new ArrayList<>();
		for (int i = 0; i < 10; i++) {
			menus.add("메뉴" + i);
		}
		menus.add("메뉴0");

		assertThat(validator.validate(request("4.0", "맛있다", menus, null, null)).menus()).hasSize(10);
	}

	@Test
	@DisplayName("사진은 10장까지 통과하고 순서를 유지한다")
	void photosTen() {
		List<Long> ids = List.of(10L, 9L, 8L, 7L, 6L, 5L, 4L, 3L, 2L, 1L);

		assertThat(validator.validate(request("4.0", "맛있다", null, ids, null)).photoIds()).containsExactlyElementsOf(ids);
	}

	@Test
	@DisplayName("사진이 11장이면 PHOTO_LIMIT_EXCEEDED")
	void photosEleven() {
		List<Long> ids = new ArrayList<>();
		for (long i = 1; i <= 11; i++) {
			ids.add(i);
		}
		assertError(request("4.0", "맛있다", null, ids, null), ReviewErrorCode.PHOTO_LIMIT_EXCEEDED);
	}

	@Test
	@DisplayName("사진 ID 가 중복이거나 null 이거나 0 이하면 INVALID_INPUT")
	void invalidPhotoIds() {
		assertError(request("4.0", "맛있다", null, List.of(1L, 1L), null), GlobalErrorCode.INVALID_INPUT);
		List<Long> withNull = new ArrayList<>();
		withNull.add(null);
		assertError(request("4.0", "맛있다", null, withNull, null), GlobalErrorCode.INVALID_INPUT);
		assertError(request("4.0", "맛있다", null, List.of(0L), null), GlobalErrorCode.INVALID_INPUT);
	}

	@Test
	@DisplayName("좌표가 범위를 벗어나면 INVALID_INPUT, 비어 있으면 통과")
	void location() {
		assertError(request("4.0", "맛있다", null, null, new ReviewLocation(90.1, 127.0)),
			GlobalErrorCode.INVALID_INPUT);
		assertError(request("4.0", "맛있다", null, null, new ReviewLocation(37.0, -180.1)),
			GlobalErrorCode.INVALID_INPUT);
		assertThat(validator.validate(request("4.0", "맛있다", null, null, new ReviewLocation(null, null))).location())
			.isNotNull();
		assertThat(validator.validate(request("4.0", "맛있다", null, null, new ReviewLocation(-90.0, 180.0))).location())
			.isNotNull();
	}

	@Test
	@DisplayName("특화 카테고리 ID 가 0 이하면 INVALID_INPUT")
	void invalidSpecialtyId() {
		ReviewCreateRequest request = new ReviewCreateRequest(new BigDecimal("4.0"), "맛있다", null, 0, null, null);

		assertError(request, GlobalErrorCode.INVALID_INPUT);
	}
}
