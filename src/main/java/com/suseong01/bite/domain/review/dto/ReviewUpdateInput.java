package com.suseong01.bite.domain.review.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * 검증·정규화를 마친 리뷰 수정 입력. FUNC-REVIEW-003
 * content 는 공백이 제거되었고 menus 는 공백·중복이 제거되었으며 컬렉션은 null 이 아니다.
 */
public record ReviewUpdateInput(
	BigDecimal rating,
	String content,
	List<String> menus,
	Integer specialtyCategoryId,
	List<Long> photoIds) {
}
