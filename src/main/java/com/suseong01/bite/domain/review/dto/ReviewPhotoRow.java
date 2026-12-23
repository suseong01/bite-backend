package com.suseong01.bite.domain.review.dto;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 리뷰에 연결된 사진 한 장(MyBatis 매핑). 응답에서 imageKey 를 URL 로 바꾼다. FUNC-REVIEW-001
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class ReviewPhotoRow {

	private Long id;
	private String imageKey;
	/** 1부터 */
	private Integer sortOrder;

}
