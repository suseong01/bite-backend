package com.suseong01.bite.domain.store.dto;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 가게의 대표 사진 S3 키(MyBatis 매핑). 응답에서 전체 URL 로 바꾼다. FUNC-STORE-004
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class StoreThumbnailRow {

	private Long storeId;
	private String imageKey;

}
