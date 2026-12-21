package com.suseong01.bite.domain.store.service;

import java.math.BigDecimal;

import org.springframework.stereotype.Component;

import com.suseong01.bite.domain.common.facade.CommonFacade;
import com.suseong01.bite.domain.store.dto.StoreAwardType;
import com.suseong01.bite.domain.store.dto.StoreListCondition;
import com.suseong01.bite.domain.store.dto.StoreListDefaults;
import com.suseong01.bite.domain.store.dto.StoreListSortDirection;
import com.suseong01.bite.domain.store.dto.StoreListSortField;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalErrorCode;

import lombok.RequiredArgsConstructor;

/**
 * 가게 목록 요청의 필터·정렬·페이지를 검증하고 조회 조건으로 바꾼다. FUNC-STORE-004
 * DB 는 보지 않는다. 지역·카테고리 존재 여부는 common 도메인 facade 로 확인한다.
 */
@Component
@RequiredArgsConstructor
public class StoreListValidator {

	static final int DEFAULT_PAGE = 0;
	static final int DEFAULT_SIZE = 20;
	static final int MAX_SIZE = 50;
	static final int MAX_KEYWORD_LENGTH = 100;

	private static final BigDecimal RATING_MIN = new BigDecimal("1.0");
	private static final BigDecimal RATING_MAX = new BigDecimal("5.0");

	private final CommonFacade commonFacade;

	/**
	 * @param regionId    없으면 전국(1)
	 * @param sort        예: {@code reviewCount,asc}. 없으면 {@code weightedScore,desc}. 방향을 생략하면 desc
	 * @param page        없으면 0
	 * @param size        없으면 20
	 * @throws BusinessException 허용하지 않는 정렬은 {@link GlobalErrorCode#INVALID_SORT},
	 *                           그 밖의 입력 오류는 {@link GlobalErrorCode#INVALID_INPUT}
	 */
	public StoreListCondition validate(Integer regionId, Integer categoryId, Integer specialtyId,
		BigDecimal ratingMin, BigDecimal ratingMax, Integer minReviews, String keyword, String award,
		String sort, Integer page, Integer size) {
		int pageNumber = page == null ? DEFAULT_PAGE : page;
		int pageSize = size == null ? DEFAULT_SIZE : size;
		if (pageNumber < 0 || pageSize < 1 || pageSize > MAX_SIZE) {
			throw invalidInput();
		}
		int region = regionId == null ? StoreListDefaults.COUNTRY_REGION_ID : regionId;
		validateRegionAndCategory(region, categoryId, specialtyId);
		validateRating(ratingMin, ratingMax);
		if (minReviews != null && minReviews < 0) {
			throw invalidInput();
		}
		String trimmedKeyword = validateKeyword(keyword);
		StoreAwardType awardType = parseAward(award);
		ParsedSort parsed = parseSort(sort);
		return new StoreListCondition(region, categoryId, specialtyId, ratingMin, ratingMax, minReviews,
			trimmedKeyword, trimmedKeyword == null ? null : StoreKeywordEscaper.escapeLike(trimmedKeyword),
			awardType, parsed.field(), parsed.direction(), pageNumber, pageSize);
	}

	private void validateRegionAndCategory(int regionId, Integer categoryId, Integer specialtyId) {
		if (!commonFacade.existsRegion(regionId)) {
			throw invalidInput();
		}
		if (categoryId != null && !commonFacade.isBaseCategory(categoryId)) {
			throw invalidInput();
		}
		if (specialtyId == null) {
			return;
		}
		// 기본 카테고리와 함께 오면 그 하위여야 하고, 혼자 오면 특화 카테고리이기만 하면 된다
		boolean valid = categoryId == null
			? commonFacade.isSpecialtyCategory(specialtyId)
			: commonFacade.isSpecialtyOf(specialtyId, categoryId);
		if (!valid) {
			throw invalidInput();
		}
	}

	/** 1.0~5.0, 0.1 단위, 하한은 상한 이하 */
	private void validateRating(BigDecimal ratingMin, BigDecimal ratingMax) {
		validateRatingValue(ratingMin);
		validateRatingValue(ratingMax);
		if (ratingMin != null && ratingMax != null && ratingMin.compareTo(ratingMax) > 0) {
			throw invalidInput();
		}
	}

	private void validateRatingValue(BigDecimal rating) {
		if (rating == null) {
			return;
		}
		boolean inRange = rating.compareTo(RATING_MIN) >= 0 && rating.compareTo(RATING_MAX) <= 0;
		// 4.00 처럼 뒤 0 이 붙은 값은 허용하려고 0 을 지운 뒤 소수 자릿수를 본다
		boolean oneDecimal = rating.stripTrailingZeros().scale() <= 1;
		if (!inRange || !oneDecimal) {
			throw invalidInput();
		}
	}

	/** 앞뒤 공백을 지운 검색어. 없으면 null. 보냈다면 1~100자여야 한다 */
	private String validateKeyword(String keyword) {
		if (keyword == null) {
			return null;
		}
		String trimmed = keyword.strip();
		if (trimmed.isEmpty() || trimmed.length() > MAX_KEYWORD_LENGTH) {
			throw invalidInput();
		}
		return trimmed;
	}

	private StoreAwardType parseAward(String award) {
		if (award == null) {
			return null;
		}
		try {
			return StoreAwardType.valueOf(award);
		} catch (IllegalArgumentException e) {
			throw invalidInput();
		}
	}

	/** {@code 필드,방향} 을 해석한다. 필드는 정확히 일치해야 하고 방향은 대소문자를 가리지 않는다 */
	private ParsedSort parseSort(String sort) {
		if (sort == null || sort.isBlank()) {
			return new ParsedSort(StoreListSortField.WEIGHTED_SCORE, StoreListSortDirection.DESC);
		}
		String[] parts = sort.split(",", -1);
		if (parts.length > 2) {
			throw new BusinessException(GlobalErrorCode.INVALID_SORT);
		}
		StoreListSortField field = StoreListSortField.fromParam(parts[0].strip());
		if (field == null) {
			throw new BusinessException(GlobalErrorCode.INVALID_SORT);
		}
		return new ParsedSort(field, parts.length == 1 ? StoreListSortDirection.DESC : parseDirection(parts[1]));
	}

	private StoreListSortDirection parseDirection(String direction) {
		return switch (direction.strip().toLowerCase()) {
			case "asc" -> StoreListSortDirection.ASC;
			case "desc" -> StoreListSortDirection.DESC;
			default -> throw new BusinessException(GlobalErrorCode.INVALID_SORT);
		};
	}

	private BusinessException invalidInput() {
		return new BusinessException(GlobalErrorCode.INVALID_INPUT);
	}

	private record ParsedSort(StoreListSortField field, StoreListSortDirection direction) {
	}
}
