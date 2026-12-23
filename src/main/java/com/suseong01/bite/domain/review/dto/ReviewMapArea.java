package com.suseong01.bite.domain.review.dto;

import java.math.BigDecimal;

/**
 * 핀 조회 범위. 지역 ID 또는 화면 영역 중 하나만 채운다. FUNC-MYP-006
 */
public record ReviewMapArea(Integer regionId, BigDecimal swLat, BigDecimal swLng, BigDecimal neLat,
	BigDecimal neLng) {
}
