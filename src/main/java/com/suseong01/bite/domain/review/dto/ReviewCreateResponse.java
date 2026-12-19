package com.suseong01.bite.domain.review.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * 리뷰 작성 응답. reviewCard(공통 문서 2.3) 필드에 specialtyCategoryId, locationVerifiedBy 를 더한다. API-REVIEW-002
 *
 * @param reviewId            리뷰 ID
 * @param rating              별점
 * @param content             본문
 * @param menus               먹은 메뉴. 없으면 []
 * @param photos              사진. 없으면 []
 * @param createdAt           작성 시각(+09:00)
 * @param reviewer            작성자
 * @param store               가게
 * @param specialtyCategoryId 선택한 특화 카테고리. 없으면 null
 * @param locationVerifiedBy  위치 인증 방식(GPS·PHOTO·EXEMPT)
 */
public record ReviewCreateResponse(
	Long reviewId,
	BigDecimal rating,
	String content,
	List<String> menus,
	List<Photo> photos,
	OffsetDateTime createdAt,
	Reviewer reviewer,
	Store store,
	Integer specialtyCategoryId,
	LocationVerifiedBy locationVerifiedBy) {

	/**
	 * @param sortOrder 1부터
	 */
	public record Photo(Long photoId, String url, Integer sortOrder) {
	}

	/**
	 * @param profileImageUrl  프로필 사진 URL. 없으면 null
	 * @param expertCategories 많이 쓴 분야 이름. 없으면 []
	 */
	public record Reviewer(Long memberId, String nickname, String profileImageUrl, List<String> expertCategories) {
	}

	public record Store(Long storeId, String name) {
	}
}
