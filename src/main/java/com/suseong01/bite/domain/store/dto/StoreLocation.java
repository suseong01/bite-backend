package com.suseong01.bite.domain.store.dto;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 가게의 영업 상태와 좌표(MyBatis 매핑용). 리뷰 사진 위치 검증에 쓴다. FUNC-REVIEW-002
 * 존재·폐업 판정은 이 값을 받는 쪽(review)이 수행한다. 좌표가 없으면 lat·lng 가 null 이고 이때 위치 검증은 면제된다.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class StoreLocation {

	/** 영업 상태(OPEN·CLOSED·SUSPENDED) */
	private StoreStatus status;
	/** 가게의 기본 카테고리 ID. 리뷰 특화 카테고리 검증에 쓴다. FUNC-REVIEW-001 */
	private Integer categoryId;
	/** 위도 WGS84. 없으면 null */
	private Double lat;
	/** 경도 WGS84. 없으면 null */
	private Double lng;

	public boolean hasCoordinates() {
		return lat != null && lng != null;
	}
}
