package com.suseong01.bite.domain.review.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * 리뷰 수정 요청 본문. 값 검증은 {@code ReviewUpdateValidator} 가 한다. API-REVIEW-005
 * 전체 교체(PUT)라 specialtyCategoryId 를 뺀 모든 필드가 필수다. 위치는 받지 않는다(다시 인증하지 않음).
 *
 * @param rating              별점 1.0~5.0, 0.1 단위
 * @param content             본문. 앞뒤 공백 제거 후 1~1000자
 * @param menus               먹은 메뉴 전체. 최대 10개, 각 1~50자. 빈 배열 허용
 * @param specialtyCategoryId 특화 카테고리. 없으면 null
 * @param photoIds            수정 후 사진 전체. 최대 10개, 배열 순서가 사진 순서. 빈 배열 허용
 */
public record ReviewUpdateRequest(
	BigDecimal rating,
	String content,
	List<String> menus,
	Integer specialtyCategoryId,
	List<Long> photoIds) {
}
