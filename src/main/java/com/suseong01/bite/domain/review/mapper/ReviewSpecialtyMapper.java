package com.suseong01.bite.domain.review.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;

import com.suseong01.bite.domain.review.dto.ReviewSpecialtyVoteRow;

/**
 * 특화 카테고리 2차 보정의 리뷰 집계. FUNC-COMMON-002
 */
@Mapper
public interface ReviewSpecialtyMapper {

	/** 공개 리뷰(작성자 ACTIVE)가 고른 특화 카테고리를 가게별로 센다. 가게 ID 순 */
	List<ReviewSpecialtyVoteRow> findSpecialtyVotes();

}
