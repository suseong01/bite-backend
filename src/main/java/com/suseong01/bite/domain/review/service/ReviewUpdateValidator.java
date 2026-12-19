package com.suseong01.bite.domain.review.service;

import org.springframework.stereotype.Component;

import com.suseong01.bite.domain.review.dto.ReviewCreateInput;
import com.suseong01.bite.domain.review.dto.ReviewCreateRequest;
import com.suseong01.bite.domain.review.dto.ReviewUpdateInput;
import com.suseong01.bite.domain.review.dto.ReviewUpdateRequest;
import com.suseong01.bite.domain.review.exception.ReviewErrorCode;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalErrorCode;

import lombok.RequiredArgsConstructor;

/**
 * 리뷰 수정 요청의 형식·범위를 검증하고 정규화한다. DB·다른 도메인은 보지 않는다. FUNC-REVIEW-003
 * 작성과 같은 규칙이라 {@link ReviewCreateValidator} 에 맡기고, 수정만의 규칙(전체 필드 필수)을 앞에서 확인한다.
 */
@Component
@RequiredArgsConstructor
public class ReviewUpdateValidator {

	private final ReviewCreateValidator createValidator;

	/**
	 * @throws BusinessException 필수 필드 누락·형식·범위 오류는 {@link GlobalErrorCode#INVALID_INPUT},
	 *                           사진이 11개 이상이면 {@link ReviewErrorCode#PHOTO_LIMIT_EXCEEDED}
	 */
	public ReviewUpdateInput validate(ReviewUpdateRequest request) {
		// 작성은 menus·photoIds 가 null 이어도 빈 목록으로 보지만, 수정은 전체 교체라 모두 보내야 한다
		if (request == null || request.rating() == null || request.content() == null || request.menus() == null
			|| request.photoIds() == null) {
			throw new BusinessException(GlobalErrorCode.INVALID_INPUT);
		}
		ReviewCreateInput input = createValidator.validate(new ReviewCreateRequest(request.rating(),
			request.content(), request.menus(), request.specialtyCategoryId(), request.photoIds(), null));
		return new ReviewUpdateInput(input.rating(), input.content(), input.menus(), input.specialtyCategoryId(),
			input.photoIds());
	}
}
