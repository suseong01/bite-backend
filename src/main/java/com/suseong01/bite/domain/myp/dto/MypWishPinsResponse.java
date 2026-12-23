package com.suseong01.bite.domain.myp.dto;

import java.util.List;

/**
 * 저장 지도 핀 응답. API-MYP-005
 *
 * @param excludedCount 좌표가 없어 핀에서 뺀 저장 가게 수
 */
public record MypWishPinsResponse(List<MypWishPinResponse> items, long excludedCount) {
}
