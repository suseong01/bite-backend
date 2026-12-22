package com.suseong01.bite.domain.myp.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

import com.suseong01.bite.domain.store.dto.StoreBadgesResponse;
import com.suseong01.bite.domain.store.dto.StoreStatus;

/**
 * 저장 목록 항목: storeCard 전체 필드 + 저장 정보. API-MYP-002
 */
public record MypWishItemResponse(
	Long storeId,
	String name,
	String categoryName,
	String specialtyName,
	String regionName,
	String areaName,
	String roadAddress,
	String thumbnailUrl,
	BigDecimal weightedScore,
	int reviewCount,
	StoreStatus status,
	StoreBadgesResponse badges,
	Long wishId,
	String reason,
	OffsetDateTime wishedAt) {
}
