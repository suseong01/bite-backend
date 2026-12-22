package com.suseong01.bite.domain.myp.dto;

import java.math.BigDecimal;

import com.suseong01.bite.domain.store.dto.StoreStatus;

/**
 * 저장 지도 핀. API-MYP-005
 */
public record MypWishPinResponse(
	Long wishId,
	Long storeId,
	String name,
	BigDecimal lat,
	BigDecimal lng,
	Integer categoryId,
	StoreStatus status,
	String reason) {
}
