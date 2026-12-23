package com.suseong01.bite.domain.myp.dto;

/**
 * 저장 메모 수정 응답. API-MYP-003
 */
public record MypWishUpdateResponse(Long wishId, String reason) {
}
