package com.suseong01.bite.domain.follow.dto;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 가게 기본 카테고리별 공개 리뷰 수. FUNC-FOLLOW-003
 */
@Getter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class FollowCategoryCount {

	private Integer categoryId;
	private String categoryName;
	private long reviewCount;

}
