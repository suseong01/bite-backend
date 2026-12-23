package com.suseong01.bite.domain.review.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.stream.LongStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.suseong01.bite.domain.review.dto.ReviewUpdateInput;
import com.suseong01.bite.domain.review.dto.ReviewUpdateRequest;
import com.suseong01.bite.domain.review.exception.ReviewErrorCode;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.ErrorCode;
import com.suseong01.bite.global.exception.GlobalErrorCode;

/**
 * 리뷰 수정 요청 검증. 전체 필드 필수 규칙과 작성과 같은 규칙의 위임, 정규화. FUNC-REVIEW-003
 * 세부 범위 규칙은 ReviewCreateValidatorTest 가 맡는다.
 */
class ReviewUpdateValidatorTest {

	private ReviewUpdateValidator validator;

	@BeforeEach
	void setUp() {
		validator = new ReviewUpdateValidator(new ReviewCreateValidator());
	}

	private ReviewUpdateRequest request(BigDecimal rating, String content, List<String> menus, Integer category,
		List<Long> photoIds) {
		return new ReviewUpdateRequest(rating, content, menus, category, photoIds);
	}

	private ReviewUpdateRequest valid() {
		return request(new BigDecimal("4.5"), "  두 번째 방문도 만족  ", List.of(" 시오라멘 ", "시오라멘", "교자"), 21,
			List.of(7002L, 7001L));
	}

	private void assertError(ReviewUpdateRequest request, ErrorCode expected) {
		assertThatThrownBy(() -> validator.validate(request))
			.isInstanceOf(BusinessException.class)
			.extracting(e -> ((BusinessException) e).getErrorCode())
			.isEqualTo(expected);
	}

	@Test
	@DisplayName("정상 입력은 본문·메뉴를 정리하고 사진 순서를 그대로 유지한다")
	void normalizes() {
		ReviewUpdateInput input = validator.validate(valid());

		assertThat(input.rating()).isEqualByComparingTo("4.5");
		assertThat(input.content()).isEqualTo("두 번째 방문도 만족");
		assertThat(input.menus()).containsExactly("시오라멘", "교자");
		assertThat(input.specialtyCategoryId()).isEqualTo(21);
		assertThat(input.photoIds()).containsExactly(7002L, 7001L);
	}

	@Test
	@DisplayName("메뉴·사진이 빈 배열이고 특화 카테고리가 null 이어도 통과한다")
	void emptyAllowed() {
		ReviewUpdateInput input = validator.validate(request(new BigDecimal("3.0"), "보통", List.of(), null, List.of()));

		assertThat(input.menus()).isEmpty();
		assertThat(input.photoIds()).isEmpty();
		assertThat(input.specialtyCategoryId()).isNull();
	}

	@Test
	@DisplayName("전체 교체라 body·rating·content·menus·photoIds 중 하나라도 없으면 INVALID_INPUT 이다")
	void requiredFields() {
		assertError(null, GlobalErrorCode.INVALID_INPUT);
		assertError(request(null, "본문", List.of(), null, List.of()), GlobalErrorCode.INVALID_INPUT);
		assertError(request(new BigDecimal("4.0"), null, List.of(), null, List.of()), GlobalErrorCode.INVALID_INPUT);
		assertError(request(new BigDecimal("4.0"), "본문", null, null, List.of()), GlobalErrorCode.INVALID_INPUT);
		assertError(request(new BigDecimal("4.0"), "본문", List.of(), null, null), GlobalErrorCode.INVALID_INPUT);
	}

	@Test
	@DisplayName("별점 범위·단위, 본문 길이, 메뉴 개수는 작성과 같은 규칙으로 INVALID_INPUT 이다")
	void sameRulesAsCreate() {
		assertError(request(new BigDecimal("0.9"), "본문", List.of(), null, List.of()), GlobalErrorCode.INVALID_INPUT);
		assertError(request(new BigDecimal("4.35"), "본문", List.of(), null, List.of()), GlobalErrorCode.INVALID_INPUT);
		assertError(request(new BigDecimal("4.0"), "   ", List.of(), null, List.of()), GlobalErrorCode.INVALID_INPUT);
		assertError(request(new BigDecimal("4.0"), "가".repeat(1001), List.of(), null, List.of()),
			GlobalErrorCode.INVALID_INPUT);
		assertError(request(new BigDecimal("4.0"), "본문", List.of("1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11"),
			null, List.of()), GlobalErrorCode.INVALID_INPUT);
		assertError(request(new BigDecimal("4.0"), "본문", List.of(), 0, List.of()), GlobalErrorCode.INVALID_INPUT);
	}

	@Test
	@DisplayName("사진 11장은 PHOTO_LIMIT_EXCEEDED, 중복·0 이하·null 사진 ID 는 INVALID_INPUT 이다")
	void photoRules() {
		List<Long> eleven = LongStream.rangeClosed(1, 11).boxed().toList();
		assertError(request(new BigDecimal("4.0"), "본문", List.of(), null, eleven), ReviewErrorCode.PHOTO_LIMIT_EXCEEDED);
		assertError(request(new BigDecimal("4.0"), "본문", List.of(), null, List.of(1L, 1L)),
			GlobalErrorCode.INVALID_INPUT);
		assertError(request(new BigDecimal("4.0"), "본문", List.of(), null, List.of(0L)), GlobalErrorCode.INVALID_INPUT);
		assertError(request(new BigDecimal("4.0"), "본문", List.of(), null, Collections.singletonList(null)),
			GlobalErrorCode.INVALID_INPUT);
	}
}
