package com.suseong01.bite.domain.review.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * MY 통계에 쓰는 reviewer_stat 한 행(MyBatis 매핑). FUNC-MYP-011
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class ReviewMyStatRow {

	private int reviewCount;
	private BigDecimal avgRating;
	/** 8구간 JSON. 키는 "1.0-1.4" … "4.5-5.0" */
	private String ratingDist;
	private LocalDateTime calculatedAt;

}
