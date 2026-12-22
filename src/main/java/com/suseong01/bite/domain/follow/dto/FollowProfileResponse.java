package com.suseong01.bite.domain.follow.dto;

import java.util.List;

/**
 * 리뷰어 프로필. followedByMe 는 비회원이면 null. FUNC-FOLLOW-003, API-FOLLOW-006
 */
public record FollowProfileResponse(
	Long memberId,
	String nickname,
	String profileImageUrl,
	long reviewCount,
	List<FollowCategoryCount> categoryReviewCounts,
	List<String> expertCategories,
	long followerCount,
	long followingCount,
	Boolean followedByMe,
	boolean isMe) {
}
