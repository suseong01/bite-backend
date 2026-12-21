package com.suseong01.bite.domain.store.dto;

import java.time.LocalDateTime;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 가게에 달린 공개 리뷰 사진 한 행(MyBatis 매핑). 응답에서 S3 키를 전체 URL 로, 시각을 +09:00 으로 바꾼다. FUNC-STORE-017
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class StorePhotoRow {

	private Long photoId;
	private String imageKey;
	private Long reviewId;
	private int sortOrder;
	/** 리뷰 작성 시각(DB 벽시계, KST) */
	private LocalDateTime createdAt;

}
