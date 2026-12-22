package com.suseong01.bite.domain.myp.dto;

import java.time.OffsetDateTime;

/**
 * 가게 저장 응답. API-MYP-001
 */
public record MypWishResponse(Long wishId, Long storeId, String reason, OffsetDateTime createdAt) {
}
