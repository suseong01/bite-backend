package com.suseong01.bite.domain.review.mapper;

import java.math.BigDecimal;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.suseong01.bite.domain.review.dto.ReviewRatingCountRow;

/**
 * MY 평점 통계 조회. FUNC-MYP-011
 */
@Mapper
public interface ReviewRatingStatMapper {

	/** 반영 리뷰(공개, 작성자 ACTIVE)의 단순 평균. 리뷰가 없으면 null */
	BigDecimal findAverageRating();

	/** 회원의 공개 리뷰를 별점별로 센다. 별점은 0.1 단위라 많아도 41행이다 */
	List<ReviewRatingCountRow> findMyRatingCounts(@Param("memberId") Long memberId);

}
