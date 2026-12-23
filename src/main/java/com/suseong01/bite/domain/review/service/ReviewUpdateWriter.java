package com.suseong01.bite.domain.review.service;

import java.util.List;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.suseong01.bite.domain.review.dto.ReviewUpdateInput;
import com.suseong01.bite.domain.review.exception.ReviewErrorCode;
import com.suseong01.bite.domain.review.mapper.ReviewMapper;
import com.suseong01.bite.domain.review.mapper.ReviewPhotoMapper;
import com.suseong01.bite.global.exception.BusinessException;

import lombok.RequiredArgsConstructor;

/**
 * 리뷰 수정만 한 트랜잭션으로 묶는다: review UPDATE → review_menu 전체 교체 → 빠진 사진 삭제 → 사진 순서 다시 매기기 → 가게 평점 갱신.
 * FUNC-REVIEW-003
 * 어느 단계든 예외가 나면 함께 롤백한다. S3 객체 삭제는 여기서 하지 않고, 돌아온 뒤(커밋 후) 서비스가 한다.
 * location_verified_by·created_at·status 는 건드리지 않는다.
 */
@Component
@RequiredArgsConstructor
public class ReviewUpdateWriter {

	private final ReviewMapper reviewMapper;
	private final ReviewPhotoMapper reviewPhotoMapper;
	private final StoreScoreRefresher storeScoreRefresher;

	/**
	 * @return 빠져서 지워진 사진의 S3 키(커밋 후 객체를 지우는 데 쓴다)
	 * @throws BusinessException 확인 뒤 리뷰가 사라졌으면 {@link ReviewErrorCode#REVIEW_NOT_FOUND},
	 *                           다시 매긴 사진 수가 {@code photoIds} 수와 다르면 {@link ReviewErrorCode#PHOTO_NOT_FOUND}
	 */
	@Transactional
	public List<String> write(Long reviewId, Long memberId, Long storeId, ReviewUpdateInput input) {
		storeScoreRefresher.lock(storeId);
		int updated = reviewMapper.updateReview(reviewId, memberId, input.rating(), input.content(),
			input.specialtyCategoryId());
		if (updated == 0) {
			throw new BusinessException(ReviewErrorCode.REVIEW_NOT_FOUND);
		}

		reviewMapper.deleteMenus(reviewId);
		if (!input.menus().isEmpty()) {
			reviewMapper.insertMenus(reviewId, input.menus());
		}

		List<Long> photoIds = input.photoIds();
		List<String> removedKeys = reviewPhotoMapper.findImageKeysNotIn(reviewId, photoIds);
		reviewPhotoMapper.deleteNotIn(reviewId, photoIds);
		// sort_order UNIQUE(review_id, sort_order) 충돌을 피하려고 먼저 비운 뒤 1부터 다시 채운다
		reviewPhotoMapper.clearSortOrder(reviewId);
		if (!photoIds.isEmpty()) {
			int reassigned = reviewPhotoMapper.reassign(reviewId, memberId, storeId, photoIds);
			// 확인과 저장 사이에 다른 요청이 사진을 가져간 경우 등: 전체 롤백
			if (reassigned != photoIds.size()) {
				throw new BusinessException(ReviewErrorCode.PHOTO_NOT_FOUND);
			}
		}
		storeScoreRefresher.refresh(storeId);
		return removedKeys;
	}
}
