package com.suseong01.bite.domain.review.dto;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 리뷰어 한 명의 전문 분야 이름 한 개(MyBatis 매핑). 여러 리뷰어를 한 번에 읽어 회원 ID 로 나눈다. FUNC-REVIEW-005
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class ReviewExpertRow {

	private Long memberId;
	private String categoryName;

}
