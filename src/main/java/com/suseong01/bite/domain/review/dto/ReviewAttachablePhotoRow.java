package com.suseong01.bite.domain.review.dto;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 리뷰에 연결할 수 있는 사진(본인이 이 가게로 올린 미연결 사진)의 id 와 위치 검증 여부. FUNC-REVIEW-001
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class ReviewAttachablePhotoRow {

	private Long id;
	/** 촬영 위치가 가게 반경 안이면 true(PHOTO 인증 재료) */
	private boolean geoVerified;

}
