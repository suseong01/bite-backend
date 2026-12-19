package com.suseong01.bite.domain.review.dto;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 리뷰 하나에 연결된 사진 한 장(MyBatis 매핑). 여러 리뷰의 사진을 한 번에 읽어 리뷰 ID 로 나눈다. FUNC-REVIEW-005
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class ReviewListPhotoRow {

	private Long reviewId;
	private Long photoId;
	private String imageKey;
	/** 1부터 */
	private Integer sortOrder;

}
