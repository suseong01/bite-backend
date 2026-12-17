package com.suseong01.bite.domain.review.dto;

import java.time.LocalDateTime;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * review_photo INSERT 용(MyBatis 매핑). review_id 는 NULL(리뷰 연결 전 상태)로 넣는다. FUNC-REVIEW-002
 * id 는 INSERT 후 생성 키가 채워진다.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class ReviewPhotoInsertRow {

	/** INSERT 후 채워지는 생성 키 */
	private Long id;
	private Long memberId;
	private Long storeId;
	private String imageKey;
	private boolean geoVerified;
	/** EXIF 촬영 시각(벽시계). 없으면 null */
	private LocalDateTime takenAt;

}
