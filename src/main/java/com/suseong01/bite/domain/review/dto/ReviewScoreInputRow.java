package com.suseong01.bite.domain.review.dto;

import java.time.LocalDateTime;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 가중치 계산 입력인 반영 리뷰 한 건(MyBatis 매핑, review ⨝ member ⨝ store 읽기 전용 조인). FUNC-RANKING-006
 * 반영 리뷰는 review.status=VISIBLE 이고 작성자 member.status=ACTIVE 인 리뷰다.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class ReviewScoreInputRow {

	private Long reviewId;
	private Long memberId;
	private Long storeId;
	/** 가게의 기본 카테고리 */
	private Integer categoryId;
	private double rating;
	private LocalDateTime createdAt;

}
