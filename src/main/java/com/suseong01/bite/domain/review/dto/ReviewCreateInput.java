package com.suseong01.bite.domain.review.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * 검증·정규화를 마친 리뷰 작성 입력. FUNC-REVIEW-001
 * content 는 공백이 제거되었고 menus 는 공백·중복이 제거되었으며 null 컬렉션은 빈 목록이다.
 */
public record ReviewCreateInput(
	BigDecimal rating,
	String content,
	List<String> menus,
	Integer specialtyCategoryId,
	List<Long> photoIds,
	ReviewLocation location) {
}
