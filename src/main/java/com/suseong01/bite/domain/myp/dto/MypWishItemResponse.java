package com.suseong01.bite.domain.myp.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

import com.suseong01.bite.domain.store.dto.StoreBadgesResponse;
import com.suseong01.bite.domain.store.dto.StoreImageSource;
import com.suseong01.bite.domain.store.dto.StoreStatus;

/**
 * 저장 목록 항목: storeCard 전체 필드 + 좌표 + 저장 정보. API-MYP-002
 *
 * @param lat 위도(WGS84). 좌표가 없는 가게는 null(지도 핀 제외)
 * @param lng 경도. 좌표가 없는 가게는 null
 */
public record MypWishItemResponse(
	Long storeId,
	String name,
	String categoryName,
	String specialtyName,
	String regionName,
	String areaName,
	String roadAddress,
	BigDecimal lat,
	BigDecimal lng,
	String thumbnailUrl,
	StoreImageSource thumbnailSource,
	BigDecimal weightedScore,
	int reviewCount,
	StoreStatus status,
	StoreBadgesResponse badges,
	Long wishId,
	String reason,
	OffsetDateTime wishedAt) {
}
