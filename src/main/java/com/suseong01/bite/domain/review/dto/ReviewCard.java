package com.suseong01.bite.domain.review.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * 목록 API 들이 함께 쓰는 reviewCard(공통 문서 2.3)의 조립 결과. API 마다 필드를 더해 자기 응답 DTO 로 옮긴다.
 * FUNC-REVIEW-005, FUNC-REVIEW-006, FUNC-REVIEW-008, FUNC-REVIEW-009
 */
public record ReviewCard(
	Long reviewId,
	BigDecimal rating,
	String content,
	List<String> menus,
	List<ReviewCreateResponse.Photo> photos,
	OffsetDateTime createdAt,
	ReviewCreateResponse.Reviewer reviewer,
	ReviewCreateResponse.Store store) {
}
