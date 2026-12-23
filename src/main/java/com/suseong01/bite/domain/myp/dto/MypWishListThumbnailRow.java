package com.suseong01.bite.domain.myp.dto;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 저장 목록 카드의 대표 사진 한 장(MyBatis 매핑). FUNC-MYP-012
 * 목록마다 담은 시각 최근 순으로 최대 4장이 한 번의 쿼리로 온다.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class MypWishListThumbnailRow {

	private Long listId;
	/** S3 키. 응답에서 전체 URL 로 바꾼다 */
	private String imageKey;

}
