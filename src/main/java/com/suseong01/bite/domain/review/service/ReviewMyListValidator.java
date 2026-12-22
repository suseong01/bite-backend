package com.suseong01.bite.domain.review.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.suseong01.bite.domain.review.dto.ReviewListSortField;
import com.suseong01.bite.domain.review.dto.ReviewMyListCondition;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalErrorCode;

/**
 * 내 리뷰 목록 요청의 연도·별점 구간·sort·page·size 를 검증하고 조회 조건으로 바꾼다. DB 는 보지 않는다. FUNC-REVIEW-009
 * 카테고리가 기본 카테고리인지는 서비스가 확인한다.
 */
@Component
public class ReviewMyListValidator {

	private static final ZoneId KST = ZoneId.of("Asia/Seoul");
	private static final int MIN_YEAR = 2000;
	private static final BigDecimal MIN_RATING = new BigDecimal("1.0");
	private static final BigDecimal MAX_RATING = new BigDecimal("5.0");

	private final ReviewListValidator listValidator;
	private final Clock clock;

	@Autowired
	public ReviewMyListValidator(ReviewListValidator listValidator) {
		this(listValidator, Clock.system(KST));
	}

	ReviewMyListValidator(ReviewListValidator listValidator, Clock clock) {
		this.listValidator = listValidator;
		this.clock = clock;
	}

	/**
	 * @param year 작성 연도(KST). 2000 이상 올해 이하
	 * @param sort {@code createdAt}·{@code rating} 만 허용. 없으면 {@code createdAt,desc}
	 * @throws BusinessException 허용하지 않는 정렬은 {@link GlobalErrorCode#INVALID_SORT},
	 *                           연도·별점·page·size 오류는 {@link GlobalErrorCode#INVALID_INPUT}
	 */
	public ReviewMyListCondition validate(Long memberId, Integer year, Integer categoryId, BigDecimal ratingMin,
		BigDecimal ratingMax, String sort, Integer page, Integer size) {
		if (year != null && (year < MIN_YEAR || year > LocalDate.now(clock.withZone(KST)).getYear())) {
			throw new BusinessException(GlobalErrorCode.INVALID_INPUT);
		}
		validateRating(ratingMin);
		validateRating(ratingMax);
		if (ratingMin != null && ratingMax != null && ratingMin.compareTo(ratingMax) > 0) {
			throw new BusinessException(GlobalErrorCode.INVALID_INPUT);
		}
		ReviewListValidator.ParsedPage pageRequest = listValidator.parsePage(page, size);
		ReviewListValidator.ParsedSort parsed = listValidator.parseSort(sort);
		// 반영도 정렬은 가게별 목록에만 있다
		if (parsed.field() == ReviewListSortField.WEIGHT) {
			throw new BusinessException(GlobalErrorCode.INVALID_SORT);
		}
		LocalDateTime createdFrom = year == null ? null : LocalDate.of(year, 1, 1).atStartOfDay();
		LocalDateTime createdTo = createdFrom == null ? null : createdFrom.plusYears(1);
		return new ReviewMyListCondition(memberId, createdFrom, createdTo, categoryId, ratingMin, ratingMax,
			parsed.field(), parsed.direction(), pageRequest.page(), pageRequest.size());
	}

	/** 1.0~5.0, 0.1 단위. 없으면 통과 */
	private void validateRating(BigDecimal rating) {
		if (rating == null) {
			return;
		}
		if (rating.compareTo(MIN_RATING) < 0 || rating.compareTo(MAX_RATING) > 0
			|| rating.stripTrailingZeros().scale() > 1) {
			throw new BusinessException(GlobalErrorCode.INVALID_INPUT);
		}
	}
}
