package com.suseong01.bite.domain.review.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

import com.suseong01.bite.domain.store.dto.StoreStatus;

/**
 * 내 리뷰 목록의 카드 한 장. reviewCard 에 status 를 더하고 store 에 지도 연동용 필드를 더한다. API-REVIEW-009
 */
public record ReviewMyItem(
	Long reviewId,
	BigDecimal rating,
	String content,
	List<String> menus,
	List<ReviewCreateResponse.Photo> photos,
	OffsetDateTime createdAt,
	ReviewCreateResponse.Reviewer reviewer,
	Store store,
	ReviewStatus status) {

	/**
	 * @param regionName 서울은 구, 그 외는 상위 시도
	 * @param areaName   동네 이름(FUNC-COMMON-004). 뽑지 못하면 null
	 * @param lat        좌표 없는 가게면 null
	 */
	public record Store(
		Long storeId,
		String name,
		String categoryName,
		String regionName,
		String areaName,
		StoreStatus status,
		BigDecimal lat,
		BigDecimal lng) {
	}
}
