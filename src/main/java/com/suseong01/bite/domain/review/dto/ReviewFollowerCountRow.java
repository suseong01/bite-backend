package com.suseong01.bite.domain.review.dto;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 회원별 팔로워 수(MyBatis 매핑, member_follow 읽기 전용 조인). FUNC-RANKING-006
 * ACTIVE 이고 반영 리뷰를 1건 이상 쓴 팔로워만 센다.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class ReviewFollowerCountRow {

	private Long memberId;
	private int followerCount;

}
