package com.suseong01.bite.domain.review.dto;

import java.math.BigDecimal;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 내 리뷰 지도의 평균 별점 요약. FUNC-MYP-008
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class ReviewMapSummary {

	/** 소수 2자리. 리뷰가 없으면 null */
	private BigDecimal avgRating;
	private long reviewCount;

}
