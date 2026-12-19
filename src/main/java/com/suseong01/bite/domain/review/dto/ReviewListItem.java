package com.suseong01.bite.domain.review.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * 가게별 리뷰 목록의 카드 한 장. reviewCard(공통 문서 2.3) 필드에 weight, bookmarked, mine 을 더한다. API-REVIEW-003
 * 사진·리뷰어·가게 모양은 리뷰 작성 응답과 같아 그 중첩 레코드를 함께 쓴다.
 *
 * @param reviewId   리뷰 ID
 * @param rating     별점
 * @param content    본문
 * @param menus      먹은 메뉴. 없으면 []
 * @param photos     사진(sortOrder 순). 없으면 []
 * @param createdAt  작성 시각(+09:00)
 * @param reviewer   작성자
 * @param store      가게
 * @param weight     반영도(소수 3자리). 배치 전이면 null
 * @param bookmarked 로그인 회원이 북마크했는지. 비회원은 false
 * @param mine       로그인 회원이 쓴 리뷰인지. 비회원은 false
 */
public record ReviewListItem(
	Long reviewId,
	BigDecimal rating,
	String content,
	List<String> menus,
	List<ReviewCreateResponse.Photo> photos,
	OffsetDateTime createdAt,
	ReviewCreateResponse.Reviewer reviewer,
	ReviewCreateResponse.Store store,
	BigDecimal weight,
	boolean bookmarked,
	boolean mine) {
}
