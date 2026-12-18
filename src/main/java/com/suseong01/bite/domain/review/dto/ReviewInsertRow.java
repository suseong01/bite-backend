package com.suseong01.bite.domain.review.dto;

import java.math.BigDecimal;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * review INSERT 용(MyBatis 매핑). status 는 DB 기본값(VISIBLE)을 쓴다. FUNC-REVIEW-001
 * id 는 INSERT 후 생성 키가 채워진다. 현재 위치 좌표는 담지 않는다.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class ReviewInsertRow {

	/** INSERT 후 채워지는 생성 키 */
	private Long id;
	private Long memberId;
	private Long storeId;
	private BigDecimal rating;
	private String content;
	/** 선택한 특화 카테고리. 없으면 null */
	private Integer specialtyCategoryId;
	private LocationVerifiedBy locationVerifiedBy;

}
