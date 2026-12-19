package com.suseong01.bite.domain.review.dto;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 리뷰 수정·삭제 전에 소유와 공개 여부를 판단하는 최소 정보(MyBatis 매핑, review ⨝ member). FUNC-REVIEW-003, FUNC-REVIEW-004
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class ReviewOwnerRow {

	private Long reviewId;
	private Long memberId;
	private Long storeId;
	private ReviewStatus status;
	/** 작성자가 탈퇴했는지 */
	private boolean memberWithdrawn;

}
