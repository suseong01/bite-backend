package com.suseong01.bite.domain.review.dto;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 리뷰 하나의 먹은 메뉴 한 개(MyBatis 매핑). 여러 리뷰의 메뉴를 한 번에 읽어 리뷰 ID 로 나눈다. FUNC-REVIEW-005
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class ReviewMenuRow {

	private Long reviewId;
	private String menuName;

}
