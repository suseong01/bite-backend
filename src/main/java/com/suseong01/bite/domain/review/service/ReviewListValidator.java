package com.suseong01.bite.domain.review.service;

import org.springframework.stereotype.Component;

import com.suseong01.bite.domain.review.dto.ReviewListCondition;
import com.suseong01.bite.domain.review.dto.ReviewListSortDirection;
import com.suseong01.bite.domain.review.dto.ReviewListSortField;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalErrorCode;

/**
 * 가게별 리뷰 목록 요청의 sort·page·size 를 검증하고 조회 조건으로 바꾼다. DB 는 보지 않는다. FUNC-REVIEW-005
 * 가게 존재 여부는 서비스가 확인한다.
 */
@Component
public class ReviewListValidator {

	static final int DEFAULT_PAGE = 0;
	static final int DEFAULT_SIZE = 20;
	static final int MAX_SIZE = 50;

	/**
	 * @param sort 예: {@code weight,desc}. 없으면 {@code createdAt,desc}. 방향을 생략하면 desc
	 * @param page 없으면 0
	 * @param size 없으면 20
	 * @throws BusinessException 허용하지 않는 정렬은 {@link GlobalErrorCode#INVALID_SORT},
	 *                           page·size 범위 오류와 잘못된 storeId 는 {@link GlobalErrorCode#INVALID_INPUT}
	 */
	public ReviewListCondition validate(Long storeId, Long memberId, String sort, Integer page, Integer size) {
		if (storeId == null || storeId <= 0) {
			throw new BusinessException(GlobalErrorCode.INVALID_INPUT);
		}
		ParsedPage pageRequest = parsePage(page, size);
		ParsedSort parsed = parseSort(sort);
		return new ReviewListCondition(storeId, memberId, parsed.field(), parsed.direction(), pageRequest.page(),
			pageRequest.size());
	}

	/** page·size 의 기본값과 범위를 적용한다. 다른 리뷰 목록(FUNC-REVIEW-006, 009)도 같이 쓴다 */
	ParsedPage parsePage(Integer page, Integer size) {
		int pageNumber = page == null ? DEFAULT_PAGE : page;
		int pageSize = size == null ? DEFAULT_SIZE : size;
		if (pageNumber < 0 || pageSize < 1 || pageSize > MAX_SIZE) {
			throw new BusinessException(GlobalErrorCode.INVALID_INPUT);
		}
		return new ParsedPage(pageNumber, pageSize);
	}

	/** {@code 필드,방향} 을 해석한다. 필드는 정확히 일치해야 하고 방향은 대소문자를 가리지 않는다 */
	ParsedSort parseSort(String sort) {
		if (sort == null || sort.isBlank()) {
			return new ParsedSort(ReviewListSortField.CREATED_AT, ReviewListSortDirection.DESC);
		}
		String[] parts = sort.split(",", -1);
		if (parts.length > 2) {
			throw new BusinessException(GlobalErrorCode.INVALID_SORT);
		}
		ReviewListSortField field = ReviewListSortField.fromParam(parts[0].strip());
		if (field == null) {
			throw new BusinessException(GlobalErrorCode.INVALID_SORT);
		}
		return new ParsedSort(field, parts.length == 1 ? ReviewListSortDirection.DESC : parseDirection(parts[1]));
	}

	private ReviewListSortDirection parseDirection(String direction) {
		return switch (direction.strip().toLowerCase()) {
			case "asc" -> ReviewListSortDirection.ASC;
			case "desc" -> ReviewListSortDirection.DESC;
			default -> throw new BusinessException(GlobalErrorCode.INVALID_SORT);
		};
	}

	record ParsedPage(int page, int size) {
	}

	record ParsedSort(ReviewListSortField field, ReviewListSortDirection direction) {
	}
}
