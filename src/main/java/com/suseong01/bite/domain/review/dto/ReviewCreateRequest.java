package com.suseong01.bite.domain.review.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * 리뷰 작성 요청 본문. 값 검증은 {@code ReviewCreateValidator} 가 한다. API-REVIEW-002
 * memberId 는 받지 않는다(로그인 회원을 쓴다).
 *
 * @param rating              별점 1.0~5.0, 0.1 단위
 * @param content             본문. 앞뒤 공백 제거 후 1~1000자
 * @param menus               먹은 메뉴. 최대 10개, 각 1~50자. 없으면 null 이거나 []
 * @param specialtyCategoryId 특화 카테고리. 없으면 null
 * @param photoIds            먼저 올린 사진 ID. 최대 10개, 배열 순서가 사진 순서. 없으면 null 이거나 []
 * @param location            현재 위치. 검증에만 쓰고 저장하지 않는다. 없으면 null
 */
public record ReviewCreateRequest(
	BigDecimal rating,
	String content,
	List<String> menus,
	Integer specialtyCategoryId,
	List<Long> photoIds,
	ReviewLocation location) {
}
