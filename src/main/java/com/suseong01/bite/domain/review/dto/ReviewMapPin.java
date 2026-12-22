package com.suseong01.bite.domain.review.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

import com.suseong01.bite.domain.store.dto.StoreStatus;

/**
 * 내 리뷰 지도 핀. FUNC-MYP-006
 */
public record ReviewMapPin(Long storeId, Long reviewId, String name, BigDecimal lat, BigDecimal lng,
	Integer categoryId, StoreStatus status, BigDecimal myRating, OffsetDateTime createdAt, String thumbnailUrl,
	String contentPreview) {
}
