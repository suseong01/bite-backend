package com.suseong01.bite.domain.review.mapper;

import java.math.BigDecimal;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.suseong01.bite.domain.review.dto.ReviewCreatedRow;
import com.suseong01.bite.domain.review.dto.ReviewDetailRow;
import com.suseong01.bite.domain.review.dto.ReviewOwnerRow;
import com.suseong01.bite.domain.review.dto.ReviewInsertRow;

/**
 * review·review_menu 테이블 접근과 리뷰 카드 조립용 조회. FUNC-REVIEW-001, FUNC-REVIEW-003, FUNC-REVIEW-004
 */
@Mapper
public interface ReviewMapper {

	/**
	 * 리뷰를 넣는다. 생성 id 는 row 에 채워진다.
	 * (member_id, store_id) UNIQUE 를 어기면 {@code DuplicateKeyException} 이 난다.
	 */
	void insertReview(ReviewInsertRow row);

	/** 메뉴를 한 행씩 넣는다. {@code menus} 가 비어 있으면 호출하지 않는다 */
	int insertMenus(@Param("reviewId") Long reviewId, @Param("menus") List<String> menus);

	/** 리뷰와 리뷰어·가게 요약. 없으면 {@code null} */
	ReviewCreatedRow findCreatedById(@Param("reviewId") Long reviewId);

	/** 리뷰 상세(리뷰어·가게·특화 카테고리 이름·반영도 포함). 숨김·탈퇴 회원 리뷰도 돌려주므로 노출 판단은 서비스가 한다. 없으면 {@code null} */
	ReviewDetailRow findDetailById(@Param("reviewId") Long reviewId);

	/** 수정·삭제 전 소유 확인용 최소 정보. 숨김·탈퇴 회원 리뷰도 돌려준다. 없으면 {@code null} */
	ReviewOwnerRow findOwner(@Param("reviewId") Long reviewId);

	/**
	 * 본인 리뷰의 별점·본문·특화 카테고리를 바꾸고 수정 시각을 갱신한다. FUNC-REVIEW-003
	 * location_verified_by·created_at·status 는 바꾸지 않는다. 바뀐 행 수가 0이면 없거나 남의 리뷰다.
	 */
	int updateReview(@Param("reviewId") Long reviewId, @Param("memberId") Long memberId,
		@Param("rating") BigDecimal rating, @Param("content") String content,
		@Param("specialtyCategoryId") Integer specialtyCategoryId);

	/** 리뷰의 메뉴를 모두 지운다(수정 시 전체 교체) */
	int deleteMenus(@Param("reviewId") Long reviewId);

	/**
	 * 본인 리뷰를 지운다. 메뉴·사진·북마크·신고·반영도는 FK CASCADE 로 함께 지워진다.
	 * 지운 행 수를 돌려주며 0이면 없거나 남의 리뷰다.
	 */
	int deleteByIdAndMember(@Param("reviewId") Long reviewId, @Param("memberId") Long memberId);

	/** 회원이 이 리뷰를 북마크했는지 */
	boolean existsBookmark(@Param("memberId") Long memberId, @Param("reviewId") Long reviewId);

	/** 리뷰의 먹은 메뉴(입력 순서) */
	List<String> findMenuNames(@Param("reviewId") Long reviewId);

	/** 리뷰어가 많이 쓴 분야 이름. 리뷰 수가 많은 순이고, 통계가 없으면 빈 목록 */
	List<String> findExpertCategoryNames(@Param("memberId") Long memberId);

}
