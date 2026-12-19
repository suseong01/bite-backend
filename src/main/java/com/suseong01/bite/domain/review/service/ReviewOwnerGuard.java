package com.suseong01.bite.domain.review.service;

import org.springframework.stereotype.Component;

import com.suseong01.bite.domain.review.dto.ReviewOwnerRow;
import com.suseong01.bite.domain.review.dto.ReviewStatus;
import com.suseong01.bite.domain.review.exception.ReviewErrorCode;
import com.suseong01.bite.domain.review.mapper.ReviewMapper;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalErrorCode;

import lombok.RequiredArgsConstructor;

/**
 * 리뷰를 고치거나 지우기 전에 "내 리뷰인지"를 확인한다. FUNC-REVIEW-003, FUNC-REVIEW-004
 * 관리자도 예외가 아니다(관리자는 숨김만 하고 수정·삭제는 하지 않는다).
 */
@Component
@RequiredArgsConstructor
public class ReviewOwnerGuard {

	private final ReviewMapper reviewMapper;

	/**
	 * 본인 리뷰를 돌려준다. 숨김 처리된 내 리뷰도 돌려준다.
	 *
	 * @throws BusinessException {@code reviewId} 가 1 미만이면 {@link GlobalErrorCode#INVALID_INPUT},
	 *                           없는 리뷰·탈퇴 회원 리뷰·남의 숨김 리뷰는 {@link ReviewErrorCode#REVIEW_NOT_FOUND},
	 *                           남의 공개 리뷰는 {@link GlobalErrorCode#FORBIDDEN}
	 */
	public ReviewOwnerRow requireOwned(Long memberId, Long reviewId) {
		if (reviewId == null || reviewId < 1) {
			throw new BusinessException(GlobalErrorCode.INVALID_INPUT);
		}
		ReviewOwnerRow review = reviewMapper.findOwner(reviewId);
		if (review == null || review.isMemberWithdrawn()) {
			throw new BusinessException(ReviewErrorCode.REVIEW_NOT_FOUND);
		}
		if (review.getMemberId().equals(memberId)) {
			return review;
		}
		// 남의 숨김 리뷰는 존재를 숨기고, 남의 공개 리뷰는 공개 자료라 존재를 숨기지 않는다
		if (review.getStatus() == ReviewStatus.HIDDEN) {
			throw new BusinessException(ReviewErrorCode.REVIEW_NOT_FOUND);
		}
		throw new BusinessException(GlobalErrorCode.FORBIDDEN);
	}
}
