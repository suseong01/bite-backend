package com.suseong01.bite.domain.review.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * 리뷰 상세 응답. reviewCard(공통 문서 2.3) 필드에 특화 카테고리, 위치 인증 방식, 상태, 수정 시각, 반영도, 북마크·내 리뷰 여부를 더한다.
 * API-REVIEW-004, API-REVIEW-005(수정 응답도 같은 형식). 사진·리뷰어·가게 모양은 리뷰 작성 응답과 같아 그 중첩 레코드를 함께 쓴다.
 *
 * @param reviewId              리뷰 ID
 * @param rating                별점
 * @param content               본문
 * @param menus                 먹은 메뉴. 없으면 []
 * @param photos                사진(sortOrder 순). 없으면 []
 * @param createdAt             작성 시각(+09:00)
 * @param reviewer              작성자
 * @param store                 가게
 * @param specialtyCategoryId   선택한 특화 카테고리. 없으면 null
 * @param specialtyCategoryName 특화 카테고리 이름. 없으면 null
 * @param locationVerifiedBy    위치 인증 방식(GPS·PHOTO·EXEMPT)
 * @param status                VISIBLE·HIDDEN. 타인에게는 항상 VISIBLE 만 보인다
 * @param updatedAt             마지막 수정 시각(+09:00)
 * @param weight                반영도(소수 3자리). 배치 전이면 null
 * @param bookmarked            로그인 회원이 북마크했는지. 비회원은 false
 * @param mine                  로그인 회원이 쓴 리뷰인지. 비회원은 false
 */
public record ReviewDetailResponse(
	Long reviewId,
	BigDecimal rating,
	String content,
	List<String> menus,
	List<ReviewCreateResponse.Photo> photos,
	OffsetDateTime createdAt,
	ReviewCreateResponse.Reviewer reviewer,
	ReviewCreateResponse.Store store,
	Integer specialtyCategoryId,
	String specialtyCategoryName,
	LocationVerifiedBy locationVerifiedBy,
	ReviewStatus status,
	OffsetDateTime updatedAt,
	BigDecimal weight,
	boolean bookmarked,
	boolean mine) {
}
