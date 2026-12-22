package com.suseong01.bite.domain.review.mapper;

import java.math.BigDecimal;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.suseong01.bite.domain.review.dto.ReviewMyStatRow;

/**
 * MY 평점 통계 조회. FUNC-MYP-011
 */
@Mapper
public interface ReviewRatingStatMapper {

	/** 반영 리뷰(공개, 작성자 ACTIVE)의 단순 평균. 리뷰가 없으면 null */
	BigDecimal findAverageRating();

	/** 배치 결과가 없으면 null */
	ReviewMyStatRow findMyStat(@Param("memberId") Long memberId);

}
