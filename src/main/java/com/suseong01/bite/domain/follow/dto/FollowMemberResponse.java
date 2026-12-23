package com.suseong01.bite.domain.follow.dto;

/**
 * 회원 요약. 팔로워·팔로잉 목록과 닉네임 검색이 같이 쓴다. API-FOLLOW-003, API-FOLLOW-004, API-FOLLOW-005
 */
public record FollowMemberResponse(
	Long memberId,
	String nickname,
	String profileImageUrl,
	long reviewCount,
	boolean followedByMe,
	boolean isMe) {
}
