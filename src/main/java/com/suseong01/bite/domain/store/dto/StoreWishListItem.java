package com.suseong01.bite.domain.store.dto;

import java.time.LocalDateTime;

/**
 * 저장 목록의 한 항목: 가게 카드와 내 저장 정보. FUNC-MYP-003
 *
 * @param createdAt 저장 시각(KST 벽시계)
 */
public record StoreWishListItem(StoreCardResponse card, Long wishId, String reason, LocalDateTime createdAt) {
}
