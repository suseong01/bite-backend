package com.suseong01.bite.domain.review.dto;

/**
 * 리뷰 작성 요청에 담긴 선택적 현재 위치(WGS84). FUNC-REVIEW-011
 * 위치 권한이 거부되면 위치 자체가 없거나 lat·lng 가 null 일 수 있다. 좌표는 인증 판정에만 쓰고 저장하지 않는다.
 *
 * @param lat 위도. 없으면 null
 * @param lng 경도. 없으면 null
 */
public record ReviewLocation(Double lat, Double lng) {

	public boolean hasCoordinates() {
		return lat != null && lng != null;
	}
}
