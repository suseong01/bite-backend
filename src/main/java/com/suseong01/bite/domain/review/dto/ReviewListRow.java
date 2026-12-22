package com.suseong01.bite.domain.review.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

/**
 * 가게별 리뷰 목록의 한 행(MyBatis 매핑, review ⨝ member ⨝ store ⟕ review_weight 읽기 전용 조인). FUNC-REVIEW-005
 * 메뉴·사진·전문 분야·북마크는 리뷰 ID 목록으로 따로 한 번에 조회해 붙인다(N+1 방지).
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@SuperBuilder
public class ReviewListRow {

	private Long reviewId;
	private BigDecimal rating;
	private String content;
	/** DB 서버 벽시계(KST). 응답에서 +09:00 을 붙인다 */
	private LocalDateTime createdAt;
	private Long memberId;
	private String nickname;
	/** 프로필 사진 S3 키. 없으면 null */
	private String profileImageKey;
	private Long storeId;
	private String storeName;
	/** 반영도. 배치 전 새 리뷰면 null */
	private BigDecimal weight;

}
