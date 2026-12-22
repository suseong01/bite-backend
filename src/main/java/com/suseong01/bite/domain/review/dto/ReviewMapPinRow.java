package com.suseong01.bite.domain.review.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.suseong01.bite.domain.store.dto.StoreStatus;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 내 리뷰 지도 핀 한 행(MyBatis 매핑). FUNC-MYP-006
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class ReviewMapPinRow {

	private Long storeId;
	private Long reviewId;
	private String name;
	private BigDecimal lat;
	private BigDecimal lng;
	private Integer categoryId;
	private StoreStatus status;
	private BigDecimal rating;
	/** DB 벽시계(KST) */
	private LocalDateTime createdAt;
	/** 첫 사진의 S3 키. 사진이 없으면 null */
	private String imageKey;
	private String content;

}
