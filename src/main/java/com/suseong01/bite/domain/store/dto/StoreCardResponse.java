package com.suseong01.bite.domain.store.dto;

import java.math.BigDecimal;

/**
 * 가게 카드(storeCard). 값이 없는 필드도 빼지 않고 null 로 보낸다. FUNC-STORE-004, API-STORE-001
 *
 * @param areaName      동네 이름(FUNC-COMMON-004). 뽑지 못하면 null
 * @param specialtyName 특화 카테고리 이름. 없으면 null
 * @param thumbnailUrl  대표 사진 전체 URL. 리뷰 사진, 없으면 TourAPI 사진, 둘 다 없으면 null
 * @param thumbnailSource thumbnailUrl 의 출처. thumbnailUrl 이 null 이면 null
 * @param weightedScore 가중 평점(소수 셋째 자리). 리뷰가 없거나 배치 전이면 null
 * @param reviewCount   배치 기준 리뷰 수
 * @param status        OPEN 또는 SUSPENDED(휴업)
 */
public record StoreCardResponse(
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
	StoreBadgesResponse badges) {
}
