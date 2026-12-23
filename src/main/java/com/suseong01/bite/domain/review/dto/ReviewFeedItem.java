package com.suseong01.bite.domain.review.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * 전체 리뷰 피드의 카드 한 장. reviewCard 필드에 bookmarked, mine 을 더한다. API-REVIEW-007
 *
 * @param bookmarked 로그인 회원이 북마크했는지. 비회원은 false
 * @param mine       로그인 회원이 쓴 리뷰인지. 비회원은 false
 */
public record ReviewFeedItem(
	Long reviewId,
	BigDecimal rating,
	String content,
	List<String> menus,
	List<ReviewCreateResponse.Photo> photos,
	OffsetDateTime createdAt,
	ReviewCreateResponse.Reviewer reviewer,
	ReviewCreateResponse.Store store,
	boolean bookmarked,
	boolean mine) {

	public static ReviewFeedItem of(ReviewCard card, boolean bookmarked, boolean mine) {
		return new ReviewFeedItem(card.reviewId(), card.rating(), card.content(), card.menus(), card.photos(),
			card.createdAt(), card.reviewer(), card.store(), bookmarked, mine);
	}
}
