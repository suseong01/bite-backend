package com.suseong01.bite.domain.review.dto;

import java.util.List;

/**
 * 홈 실시간 리뷰 띠 응답. API-REVIEW-008
 *
 * @param items  reviewCard 목록. reviewId 내림차순. 새 리뷰가 없으면 []
 * @param lastId 다음 호출의 after 값. items 가 있으면 가장 큰 reviewId, 없으면 요청한 after 그대로(없었으면 null)
 */
public record ReviewLiveResponse(
	List<ReviewCard> items,
	Long lastId) {
}
