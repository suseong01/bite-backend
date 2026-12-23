package com.suseong01.bite.domain.review.service;

import java.util.ArrayList;
import java.util.List;

import com.suseong01.bite.domain.review.dto.ReviewAttachablePhotoRow;
import com.suseong01.bite.domain.review.dto.ReviewPhotoInsertRow;
import com.suseong01.bite.domain.review.dto.ReviewPhotoRow;
import com.suseong01.bite.domain.review.mapper.ReviewPhotoMapper;

/**
 * 테스트용 review_photo 매퍼. MyBatis 처럼 INSERT 후 생성 id 를 채운다(필드 주입을 흉내).
 */
class FakeReviewPhotoMapper implements ReviewPhotoMapper {

	final List<ReviewPhotoInsertRow> inserted = new ArrayList<>();
	long seq = 7000;
	/** 이 순번(1부터) INSERT 에서 예외를 던진다. 0이면 던지지 않음 */
	int failAt = 0;

	@Override
	public void insert(ReviewPhotoInsertRow row) {
		if (failAt > 0 && inserted.size() + 1 == failAt) {
			throw new IllegalStateException("insert 실패(테스트)");
		}
		setId(row, ++seq);
		inserted.add(row);
	}

	// 리뷰 작성(FUNC-REVIEW-001)·수정(FUNC-REVIEW-003)·삭제(FUNC-REVIEW-004) 쪽 메서드는 이 테스트에서 쓰지 않는다
	@Override
	public List<ReviewAttachablePhotoRow> findAttachable(Long memberId, Long storeId, List<Long> photoIds) {
		throw new UnsupportedOperationException();
	}

	@Override
	public int attachToReview(Long reviewId, Long memberId, Long storeId, List<Long> photoIds) {
		throw new UnsupportedOperationException();
	}

	@Override
	public List<Long> findUpdatableIds(Long reviewId, Long memberId, Long storeId, List<Long> photoIds) {
		throw new UnsupportedOperationException();
	}

	@Override
	public List<String> findImageKeysNotIn(Long reviewId, List<Long> keepIds) {
		throw new UnsupportedOperationException();
	}

	@Override
	public int deleteNotIn(Long reviewId, List<Long> keepIds) {
		throw new UnsupportedOperationException();
	}

	@Override
	public int clearSortOrder(Long reviewId) {
		throw new UnsupportedOperationException();
	}

	@Override
	public int reassign(Long reviewId, Long memberId, Long storeId, List<Long> photoIds) {
		throw new UnsupportedOperationException();
	}

	@Override
	public List<String> findImageKeysByReviewId(Long reviewId) {
		throw new UnsupportedOperationException();
	}

	@Override
	public List<ReviewPhotoRow> findByReviewId(Long reviewId) {
		throw new UnsupportedOperationException();
	}

	@Override
	public List<Long> findExpiredUnattachedIds(Long afterId, int limit) {
		throw new UnsupportedOperationException();
	}

	@Override
	public String lockUnattachedImageKey(Long photoId) {
		throw new UnsupportedOperationException();
	}

	@Override
	public int deleteUnattached(Long photoId) {
		throw new UnsupportedOperationException();
	}

	private static void setId(ReviewPhotoInsertRow row, long id) {
		try {
			var field = ReviewPhotoInsertRow.class.getDeclaredField("id");
			field.setAccessible(true);
			field.set(row, id);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}
}
