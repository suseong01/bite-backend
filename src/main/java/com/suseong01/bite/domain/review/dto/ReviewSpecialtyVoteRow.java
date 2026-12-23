package com.suseong01.bite.domain.review.dto;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 가게·특화 카테고리별 리뷰 선택 수(MyBatis 매핑용). FUNC-COMMON-002
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class ReviewSpecialtyVoteRow {

	private Long storeId;
	/** 가게의 현재 기본 카테고리 */
	private Integer categoryId;
	private Integer specialtyCategoryId;
	private int voteCount;

}
