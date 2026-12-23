package com.suseong01.bite.domain.review.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.common.facade.CommonStorageFacade;
import com.suseong01.bite.domain.review.dto.ReviewOwnerRow;
import com.suseong01.bite.global.exception.BusinessException;

import lombok.RequiredArgsConstructor;

/**
 * 리뷰 삭제. 본인 확인 → 삭제(한 트랜잭션) → 커밋 후 S3 사진 객체 삭제. FUNC-REVIEW-004
 * 숨김 처리된 내 리뷰도, 제재 중인 회원도 지울 수 있으므로 제재 여부는 보지 않는다.
 * 가게 평점·랭킹은 다음 새벽 배치에서 반영한다.
 */
@Service
@RequiredArgsConstructor
public class ReviewDeleteService {

	private final ReviewOwnerGuard ownerGuard;
	private final ReviewDeleteWriter writer;
	private final CommonStorageFacade storageFacade;

	/**
	 * @throws BusinessException 없는 리뷰·남의 숨김 리뷰는 {@code REVIEW_NOT_FOUND}, 남의 공개 리뷰는 {@code FORBIDDEN}
	 */
	public void delete(Long memberId, Long reviewId) {
		ReviewOwnerRow review = ownerGuard.requireOwned(memberId, reviewId);
		List<String> imageKeys = writer.delete(reviewId, memberId, review.getStoreId());
		// writer 가 돌아온 시점에 DB 는 커밋됐다. S3 삭제는 실패해도 응답은 성공이고 고아 객체는 운영에서 정리한다
		if (!imageKeys.isEmpty()) {
			storageFacade.deleteQuietly(imageKeys);
		}
	}
}
