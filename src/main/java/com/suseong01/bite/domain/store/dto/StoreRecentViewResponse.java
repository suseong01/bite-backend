package com.suseong01.bite.domain.store.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * 가게 카드(storeCard) 전체 필드 + 마지막으로 본 시각. FUNC-STORE-016, API-STORE-013
 *
 * @param status   폐업 가게도 남기므로 CLOSED 일 수 있다
 * @param viewedAt 마지막으로 본 시각(+09:00)
 */
public record StoreRecentViewResponse(
	Long storeId,
	String name,
	String categoryName,
	String specialtyName,
	String regionName,
	String areaName,
	String roadAddress,
	String thumbnailUrl,
	StoreImageSource thumbnailSource,
	BigDecimal weightedScore,
	int reviewCount,
	StoreStatus status,
	StoreBadgesResponse badges,
	OffsetDateTime viewedAt) {

	public static StoreRecentViewResponse of(StoreCardResponse card, OffsetDateTime viewedAt) {
		return new StoreRecentViewResponse(card.storeId(), card.name(), card.categoryName(), card.specialtyName(),
			card.regionName(), card.areaName(), card.roadAddress(), card.thumbnailUrl(),
			card.thumbnailSource(), card.weightedScore(),
			card.reviewCount(), card.status(), card.badges(), viewedAt);
	}
}
