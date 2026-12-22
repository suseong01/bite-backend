package com.suseong01.bite.domain.follow.dto;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 회원 요약 한 행(member_follow·member·review 읽기 전용 조인). FUNC-FOLLOW-002, FUNC-FOLLOW-005
 */
@Getter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class FollowMemberRow {

	private Long memberId;
	private String nickname;
	/** 프로필 사진 S3 키. 없으면 null */
	private String profileImageKey;
	private long reviewCount;
	private boolean followedByMe;

}
