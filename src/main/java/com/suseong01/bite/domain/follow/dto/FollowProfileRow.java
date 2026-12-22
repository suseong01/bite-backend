package com.suseong01.bite.domain.follow.dto;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 리뷰어 프로필 본문 한 행. FUNC-FOLLOW-003
 */
@Getter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class FollowProfileRow {

	private Long memberId;
	private String nickname;
	private String profileImageKey;
	private long reviewCount;
	private long followerCount;
	private long followingCount;
	private boolean followedByMe;

}
