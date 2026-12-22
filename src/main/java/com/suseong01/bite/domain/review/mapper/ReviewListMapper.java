package com.suseong01.bite.domain.review.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.suseong01.bite.domain.review.dto.ReviewExpertRow;
import com.suseong01.bite.domain.review.dto.ReviewListPhotoRow;
import com.suseong01.bite.domain.review.dto.ReviewListRow;
import com.suseong01.bite.domain.review.dto.ReviewListSortDirection;
import com.suseong01.bite.domain.review.dto.ReviewListSortField;
import com.suseong01.bite.domain.review.dto.ReviewMenuRow;
import com.suseong01.bite.domain.review.dto.ReviewMyListCondition;
import com.suseong01.bite.domain.review.dto.ReviewMyRow;

/**
 * 리뷰 목록(가게별·전체 피드·실시간 띠·내 리뷰) 조회. FUNC-REVIEW-005, FUNC-REVIEW-006, FUNC-REVIEW-008, FUNC-REVIEW-009
 * 목록 본문은 한 쿼리로 읽고, 메뉴·사진·전문 분야·북마크는 페이지에 담긴 ID 목록으로 쿼리 하나씩만 읽는다(N+1 방지).
 * 이 쿼리들의 {@code reviewIds}·{@code memberIds} 는 비어 있으면 안 된다(빈 {@code IN ()} 은 SQL 오류).
 * 호출하는 쪽이 빈 목록이면 부르지 않는다.
 */
@Mapper
public interface ReviewListMapper {

	/**
	 * 가게의 공개 리뷰 한 페이지. 조건은 {@code review.status = VISIBLE} 이고 작성자가 {@code ACTIVE}.
	 * 정렬 값이 같으면 reviewId 내림차순이며, weight 정렬에서 null(배치 전)은 방향과 관계없이 맨 뒤다.
	 */
	List<ReviewListRow> findPage(@Param("storeId") Long storeId, @Param("sortField") ReviewListSortField sortField,
		@Param("sortDirection") ReviewListSortDirection sortDirection, @Param("offset") long offset,
		@Param("size") int size);

	/**
	 * 전체 가게의 공개 리뷰 한 페이지(최신순, 같으면 reviewId 내림차순). weight 는 채우지 않는다. FUNC-REVIEW-006
	 *
	 * @param categoryId 가게 기본 카테고리. null 이면 전체
	 * @param followerId 있으면 이 회원이 팔로우한 작성자의 리뷰만. FUNC-FOLLOW-004
	 */
	List<ReviewListRow> findFeed(@Param("categoryId") Integer categoryId, @Param("followerId") Long followerId,
		@Param("offset") long offset, @Param("size") int size);

	/** {@link #findFeed} 와 같은 조건의 전체 리뷰 수 */
	long countFeed(@Param("categoryId") Integer categoryId, @Param("followerId") Long followerId);

	/** 한 회원의 공개 리뷰 한 페이지(최신순, 같으면 reviewId 내림차순). FUNC-FOLLOW-003 */
	List<ReviewListRow> findByMember(@Param("memberId") Long memberId, @Param("offset") long offset,
		@Param("size") int size);

	/** {@link #findByMember} 와 같은 조건의 전체 리뷰 수 */
	long countByMember(@Param("memberId") Long memberId);

	/**
	 * reviewId 내림차순 공개 리뷰. weight 는 채우지 않는다. FUNC-REVIEW-008
	 *
	 * @param after 이 ID 보다 큰 리뷰만. null 이면 전체에서
	 */
	List<ReviewListRow> findLive(@Param("after") Long after, @Param("limit") int limit);

	/** 회원 본인의 리뷰 한 페이지(숨김 포함). 정렬 값이 같으면 reviewId 내림차순. FUNC-REVIEW-009 */
	List<ReviewMyRow> findMine(@Param("condition") ReviewMyListCondition condition);

	/** {@link #findMine} 과 같은 조건의 전체 리뷰 수 */
	long countMine(@Param("condition") ReviewMyListCondition condition);

	/** {@link #findPage} 와 같은 조건의 전체 리뷰 수 */
	long countByStore(@Param("storeId") Long storeId);

	/** 리뷰들의 먹은 메뉴. 리뷰 ID, 입력 순서 순 */
	List<ReviewMenuRow> findMenus(@Param("reviewIds") List<Long> reviewIds);

	/** 리뷰들에 연결된 사진. 리뷰 ID, sort_order 순 */
	List<ReviewListPhotoRow> findPhotos(@Param("reviewIds") List<Long> reviewIds);

	/** 리뷰어들의 전문 분야 이름. 회원 ID 별로 리뷰 수 많은 순 */
	List<ReviewExpertRow> findExperts(@Param("memberIds") List<Long> memberIds);

	/** {@code reviewIds} 중 이 회원이 북마크한 리뷰 ID */
	List<Long> findBookmarkedReviewIds(@Param("memberId") Long memberId, @Param("reviewIds") List<Long> reviewIds);

}
