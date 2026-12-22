package com.suseong01.bite.domain.myp.dto;

/**
 * 가게 저장 요청. API-MYP-001
 */
public record MypWishCreateRequest(Long storeId, String reason) {
}
