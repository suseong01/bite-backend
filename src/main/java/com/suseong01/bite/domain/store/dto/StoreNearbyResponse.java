package com.suseong01.bite.domain.store.dto;

import java.math.BigDecimal;

/**
 * 가게 카드(storeCard) 전체 필드 + 현재 위치에서의 거리. FUNC-STORE-007, API-STORE-004
 *
 * @param distanceM 직선거리(m, 정수, 반올림)
 */
public record StoreNearbyResponse(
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
	int distanceM) {

	public static StoreNearbyResponse of(StoreCardResponse card, int distanceM) {
		return new StoreNearbyResponse(card.storeId(), card.name(), card.categoryName(), card.specialtyName(),
			card.regionName(), card.areaName(), card.roadAddress(), card.thumbnailUrl(),
			card.thumbnailSource(), card.weightedScore(),
			card.reviewCount(), card.status(), card.badges(), distanceM);
	}
}
