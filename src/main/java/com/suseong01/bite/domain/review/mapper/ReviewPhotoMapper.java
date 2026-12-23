package com.suseong01.bite.domain.review.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.suseong01.bite.domain.review.dto.ReviewAttachablePhotoRow;
import com.suseong01.bite.domain.review.dto.ReviewPhotoInsertRow;
import com.suseong01.bite.domain.review.dto.ReviewPhotoRow;

/**
 * review_photo 테이블 접근. FUNC-REVIEW-002, FUNC-REVIEW-001, FUNC-REVIEW-003, FUNC-REVIEW-004
 */
@Mapper
public interface ReviewPhotoMapper {

	/** 리뷰 연결 전(review_id NULL) 사진 한 행을 넣는다. 생성 id 는 row 에 채워진다 */
	void insert(ReviewPhotoInsertRow row);

	/**
	 * 리뷰에 연결할 수 있는 사진만 돌려준다: 본인이 이 가게로 올린 미연결(review_id NULL) 사진. FUNC-REVIEW-001
	 * 결과 수가 {@code photoIds} 수와 다르면 없는·남의·다른 가게·이미 연결된 사진이 섞인 것이다. {@code photoIds} 는 비어 있으면 안 된다.
	 */
	List<ReviewAttachablePhotoRow> findAttachable(@Param("memberId") Long memberId, @Param("storeId") Long storeId,
		@Param("photoIds") List<Long> photoIds);

	/**
	 * 사진을 리뷰에 연결하고 {@code photoIds} 순서대로 sort_order 를 1부터 매긴다. 바뀐 행 수를 돌려준다.
	 * 조회 후 다른 요청이 먼저 연결했다면 조건({@code review_id IS NULL})에서 빠져 행 수가 줄어든다.
	 * {@code photoIds} 는 비어 있으면 안 된다.
	 */
	int attachToReview(@Param("reviewId") Long reviewId, @Param("memberId") Long memberId,
		@Param("storeId") Long storeId, @Param("photoIds") List<Long> photoIds);

	/**
	 * 수정으로 리뷰에 둘 수 있는 사진의 ID: 이 리뷰에 이미 연결된 사진, 또는 본인이 이 가게로 올린 미연결 사진. FUNC-REVIEW-003
	 * 결과 수가 {@code photoIds} 수와 다르면 없는·남의·다른 가게·다른 리뷰 사진이 섞인 것이다. {@code photoIds} 는 비어 있으면 안 된다.
	 */
	List<Long> findUpdatableIds(@Param("reviewId") Long reviewId, @Param("memberId") Long memberId,
		@Param("storeId") Long storeId, @Param("photoIds") List<Long> photoIds);

	/** 이 리뷰의 사진 중 {@code keepIds} 에 없는(수정으로 빠지는) 사진의 S3 키. {@code keepIds} 가 비면 전부 */
	List<String> findImageKeysNotIn(@Param("reviewId") Long reviewId, @Param("keepIds") List<Long> keepIds);

	/** 이 리뷰의 사진 중 {@code keepIds} 에 없는 행을 지운다. {@code keepIds} 가 비면 전부 지운다 */
	int deleteNotIn(@Param("reviewId") Long reviewId, @Param("keepIds") List<Long> keepIds);

	/** 이 리뷰 사진의 sort_order 를 모두 NULL 로 비운다. UNIQUE(review_id, sort_order) 충돌 없이 다시 매기려는 준비다 */
	int clearSortOrder(@Param("reviewId") Long reviewId);

	/**
	 * 사진을 이 리뷰에 연결하고 {@code photoIds} 순서대로 sort_order 를 1부터 다시 매긴다. 바뀐 행 수를 돌려준다.
	 * 조건은 {@link #findUpdatableIds} 와 같고, 조건에서 빠진 사진이 있으면 행 수가 줄어든다. {@code photoIds} 는 비어 있으면 안 된다.
	 */
	int reassign(@Param("reviewId") Long reviewId, @Param("memberId") Long memberId,
		@Param("storeId") Long storeId, @Param("photoIds") List<Long> photoIds);

	/** 리뷰에 연결된 사진의 S3 키. 리뷰를 지우기 전에 읽어 둔다 */
	List<String> findImageKeysByReviewId(@Param("reviewId") Long reviewId);

	/** 리뷰에 연결된 사진(sort_order 순) */
	List<ReviewPhotoRow> findByReviewId(@Param("reviewId") Long reviewId);

	/** 올린 지 24시간이 지난 미연결 사진 ID. {@code afterId} 보다 큰 것부터 id 순으로 {@code limit} 개. FUNC-REVIEW-002 */
	List<Long> findExpiredUnattachedIds(@Param("afterId") Long afterId, @Param("limit") int limit);

	/** 미연결 사진 행을 잠그고 S3 키를 돌려준다. 이미 연결·삭제됐거나 다른 트랜잭션이 잡고 있으면 null. FUNC-REVIEW-002 */
	String lockUnattachedImageKey(@Param("photoId") Long photoId);

	/** 미연결 사진 한 행을 지운다. 리뷰에 연결된 사진은 지우지 않는다. FUNC-REVIEW-002 */
	int deleteUnattached(@Param("photoId") Long photoId);

}
