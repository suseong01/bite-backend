package com.suseong01.bite.domain.store.dto;

import java.util.List;

/**
 * 저장 지도 핀과 좌표가 없어 뺀 가게 수. FUNC-MYP-004
 */
public record StoreWishPins(List<StoreWishPinRow> items, long excludedCount) {
}
