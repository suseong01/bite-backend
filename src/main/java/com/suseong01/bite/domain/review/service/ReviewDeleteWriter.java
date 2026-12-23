package com.suseong01.bite.domain.review.service;

import java.util.List;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.suseong01.bite.domain.review.exception.ReviewErrorCode;
import com.suseong01.bite.domain.review.mapper.ReviewMapper;
import com.suseong01.bite.domain.review.mapper.ReviewPhotoMapper;
import com.suseong01.bite.global.exception.BusinessException;

import lombok.RequiredArgsConstructor;

/**
 * 리뷰 삭제만 한 트랜잭션으로 묶는다: 사진 키 읽기 → review 삭제(메뉴·사진·북마크·신고·반영도는 FK CASCADE) → 가게 평점 갱신.
 * FUNC-REVIEW-004
 * S3 객체 삭제는 여기서 하지 않는다. 이 메서드가 돌아온 뒤(커밋 후) 서비스가 한다.
 */
@Component
@RequiredArgsConstructor
public class ReviewDeleteWriter {

	private final ReviewMapper reviewMapper;
	private final ReviewPhotoMapper reviewPhotoMapper;
	private final StoreScoreRefresher storeScoreRefresher;

	/**
	 * @return 지운 리뷰에 연결돼 있던 사진의 S3 키(커밋 후 객체를 지우는 데 쓴다)
	 * @throws BusinessException 확인 뒤 다른 요청이 먼저 지웠다면 {@link ReviewErrorCode#REVIEW_NOT_FOUND}
	 */
	@Transactional
	public List<String> delete(Long reviewId, Long memberId, Long storeId) {
		storeScoreRefresher.lock(storeId);
		List<String> imageKeys = reviewPhotoMapper.findImageKeysByReviewId(reviewId);
		if (reviewMapper.deleteByIdAndMember(reviewId, memberId) == 0) {
			throw new BusinessException(ReviewErrorCode.REVIEW_NOT_FOUND);
		}
		storeScoreRefresher.refresh(storeId);
		return imageKeys;
	}
}
