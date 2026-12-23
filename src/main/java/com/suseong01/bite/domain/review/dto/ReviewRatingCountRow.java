package com.suseong01.bite.domain.review.dto;

import java.math.BigDecimal;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 내가 준 별점 하나와 그 별점을 준 리뷰 수(MyBatis 매핑). FUNC-MYP-011
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class ReviewRatingCountRow {

	private BigDecimal rating;
	private int reviewCount;

}
