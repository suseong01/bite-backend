package com.suseong01.bite.domain.review.dto;

import java.math.BigDecimal;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 지역 묶음 계산에 쓰는 내 리뷰 한 건(MyBatis 매핑). FUNC-MYP-010
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class ReviewMapStoreRow {

	/** 묶음 지역: 서울은 구, 그 외는 시도 */
	private Integer regionId;
	private String regionName;
	private Long storeId;
	private String name;
	private BigDecimal lat;
	private BigDecimal lng;
	private BigDecimal rating;

}
