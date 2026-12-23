package com.suseong01.bite.domain.review.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 리뷰 상세 한 건(MyBatis 매핑, review ⨝ member ⨝ store 와 category·review_weight 읽기 전용 조인). FUNC-REVIEW-003
 * 메뉴·사진·전문 분야·북마크는 따로 조회한다.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class ReviewDetailRow {

	private Long reviewId;
	private BigDecimal rating;
	private String content;
	private Integer specialtyCategoryId;
	/** 특화 카테고리 이름. 선택하지 않았으면 null */
	private String specialtyCategoryName;
	private LocationVerifiedBy locationVerifiedBy;
	private ReviewStatus status;
	/** DB 서버 벽시계(KST). 응답에서 +09:00 을 붙인다 */
	private LocalDateTime createdAt;
	private LocalDateTime updatedAt;
	/** 반영도. 배치 전이거나 숨김 리뷰면 null */
	private BigDecimal weight;
	private Long memberId;
	private String nickname;
	/** 프로필 사진 S3 키. 없으면 null */
	private String profileImageKey;
	/** 작성자가 탈퇴했는지. 탈퇴 회원의 리뷰는 아무에게도 보이지 않는다 */
	private boolean memberWithdrawn;
	private Long storeId;
	private String storeName;

}
