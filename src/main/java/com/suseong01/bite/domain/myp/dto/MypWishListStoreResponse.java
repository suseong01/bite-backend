package com.suseong01.bite.domain.myp.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

import com.suseong01.bite.domain.store.dto.StoreImageSource;

/**
 * 저장 목록 상세의 가게 한 곳. 지도 화면에 필요한 값만 담은 간소판이다. API-MYP-015
 *
 * @param storeId       가게 ID
 * @param name          가게 이름
 * @param categoryName  기본 카테고리 이름
 * @param regionName    지역 이름(서울은 구, 그 외는 시도)
 * @param areaName      동네 이름(FUNC-COMMON-004). 뽑지 못하면 null
 * @param roadAddress   도로명 주소. 없으면 null
 * @param lat           위도. 좌표가 없으면 null(지도 핀 제외)
 * @param lng           경도. 좌표가 없으면 null
 * @param weightedScore 가중 평점. 리뷰가 없거나 배치 전이면 null
 * @param thumbnailUrl  대표 사진 전체 URL. 리뷰 사진, 없으면 TourAPI 사진, 둘 다 없으면 null
 * @param thumbnailSource thumbnailUrl 의 출처. thumbnailUrl 이 null 이면 null
 * @param status        영업 상태
 * @param wishId        저장 ID
 * @param reason        저장 메모. 없으면 null
 * @param addedAt       이 목록에 담은 시각(+09:00)
 */
public record MypWishListStoreResponse(
	Long storeId,
	String name,
	String categoryName,
	String regionName,
	String areaName,
	String roadAddress,
	BigDecimal lat,
	BigDecimal lng,
	BigDecimal weightedScore,
	String thumbnailUrl,
	StoreImageSource thumbnailSource,
	MypStoreStatus status,
	Long wishId,
	String reason,
	OffsetDateTime addedAt) {
}
