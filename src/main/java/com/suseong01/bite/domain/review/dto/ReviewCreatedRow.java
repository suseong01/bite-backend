package com.suseong01.bite.domain.review.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 방금 만든 리뷰와 리뷰어·가게 요약(MyBatis 매핑, review ⨝ member ⨝ store 읽기 전용 조인). FUNC-REVIEW-001
 * 메뉴·사진·전문 분야는 따로 조회한다.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class ReviewCreatedRow {

	private Long reviewId;
	private BigDecimal rating;
	private String content;
	private Integer specialtyCategoryId;
	private LocationVerifiedBy locationVerifiedBy;
	/** DB 서버 벽시계(KST). 응답에서 +09:00 을 붙인다 */
	private LocalDateTime createdAt;
	private Long memberId;
	private String nickname;
	/** 프로필 사진 S3 키. 없으면 null */
	private String profileImageKey;
	private Long storeId;
	private String storeName;

}
