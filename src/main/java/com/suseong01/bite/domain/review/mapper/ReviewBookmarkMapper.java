package com.suseong01.bite.domain.review.mapper;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.suseong01.bite.domain.review.dto.ReviewBookmarkRow;

/**
 * 리뷰 북마크(review_bookmark). 모두 회원 ID 조건으로 본인 것만 다룬다. FUNC-MYP-005
 */
@Mapper
public interface ReviewBookmarkMapper {

	/** 북마크할 수 있는 리뷰인지: 공개(VISIBLE)이고 작성자가 ACTIVE */
	boolean existsBookmarkable(@Param("reviewId") Long reviewId);

	/** 이미 있으면 아무것도 바꾸지 않는다(처음 북마크한 시각 유지) */
	void insert(@Param("memberId") Long memberId, @Param("reviewId") Long reviewId);

	LocalDateTime findCreatedAt(@Param("memberId") Long memberId, @Param("reviewId") Long reviewId);

	void delete(@Param("memberId") Long memberId, @Param("reviewId") Long reviewId);

	/** 공개 리뷰·ACTIVE 작성자만. 북마크 최신순, 같으면 reviewId 내림차순 */
	List<ReviewBookmarkRow> findPage(@Param("memberId") Long memberId, @Param("offset") long offset,
		@Param("size") int size);

	/** {@link #findPage} 와 같은 조건의 전체 수 */
	long count(@Param("memberId") Long memberId);

}
