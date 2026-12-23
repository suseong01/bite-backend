package com.suseong01.bite.domain.store.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 저장 목록의 한 항목: 가게 카드와 내 저장 정보, 가게 좌표. FUNC-MYP-003
 *
 * @param createdAt 저장 시각(KST 벽시계)
 * @param lat       위도. 좌표가 없는 가게는 null
 * @param lng       경도. 좌표가 없는 가게는 null
 */
public record StoreWishListItem(StoreCardResponse card, Long wishId, String reason, LocalDateTime createdAt,
	BigDecimal lat, BigDecimal lng) {
}
