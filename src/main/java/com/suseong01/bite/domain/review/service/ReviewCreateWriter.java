package com.suseong01.bite.domain.review.service;

import java.util.List;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.suseong01.bite.domain.review.dto.ReviewInsertRow;
import com.suseong01.bite.domain.review.exception.ReviewErrorCode;
import com.suseong01.bite.domain.review.mapper.ReviewMapper;
import com.suseong01.bite.domain.review.mapper.ReviewPhotoMapper;
import com.suseong01.bite.global.exception.BusinessException;

import lombok.RequiredArgsConstructor;

/**
 * 리뷰 저장만 한 트랜잭션으로 묶는다: review → review_menu → review_photo 연결 → 가게 평점 갱신. FUNC-REVIEW-001
 * 어느 단계든 예외가 나면 함께 롤백한다(AC-REVIEW-001-03, 04). 비즈니스 예외도 런타임 예외라 롤백된다.
 */
@Component
@RequiredArgsConstructor
public class ReviewCreateWriter {

	private final ReviewMapper reviewMapper;
	private final ReviewPhotoMapper reviewPhotoMapper;
	private final StoreScoreRefresher storeScoreRefresher;

	/**
	 * 리뷰·메뉴를 넣고 사진을 {@code photoIds} 순서대로 연결한다.
	 *
	 * @return 생성된 리뷰 ID
	 * @throws BusinessException (member_id, store_id) UNIQUE 위반이면 {@link ReviewErrorCode#REVIEW_ALREADY_EXISTS},
	 *                           연결된 사진 수가 {@code photoIds} 수와 다르면 {@link ReviewErrorCode#PHOTO_NOT_FOUND}
	 */
	@Transactional
	public Long write(ReviewInsertRow review, List<String> menus, List<Long> photoIds) {
		storeScoreRefresher.lock(review.getStoreId());
		try {
			reviewMapper.insertReview(review);
		} catch (DuplicateKeyException e) {
			// 동시 요청 포함: 먼저 들어간 1건만 남는다. AC-REVIEW-001-02
			throw new BusinessException(ReviewErrorCode.REVIEW_ALREADY_EXISTS);
		}
		Long reviewId = review.getId();
		if (!menus.isEmpty()) {
			reviewMapper.insertMenus(reviewId, menus);
		}
		if (!photoIds.isEmpty()) {
			int attached = reviewPhotoMapper.attachToReview(reviewId, review.getMemberId(), review.getStoreId(),
				photoIds);
			// 조회와 저장 사이에 다른 요청이 먼저 연결한 경우 등: 전체 롤백
			if (attached != photoIds.size()) {
				throw new BusinessException(ReviewErrorCode.PHOTO_NOT_FOUND);
			}
		}
		storeScoreRefresher.refresh(review.getStoreId());
		return reviewId;
	}
}
