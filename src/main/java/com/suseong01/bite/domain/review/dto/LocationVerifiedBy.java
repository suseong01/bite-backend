package com.suseong01.bite.domain.review.dto;

/**
 * 리뷰 방문 위치 인증 통과 방식. FUNC-REVIEW-011
 * DB {@code review.location_verified_by} ENUM, API-REVIEW-002 응답 {@code locationVerifiedBy}와 1:1로 대응한다.
 */
public enum LocationVerifiedBy {

	/** 현재 위치가 가게 반경(500m) 안 */
	GPS,

	/** 첨부 사진 중 촬영 위치가 반경 안인 사진이 있음 */
	PHOTO,

	/** 가게 좌표가 없어 거리를 잴 수 없어 면제 */
	EXEMPT
}
