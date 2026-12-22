package com.suseong01.bite.domain.review.dto;

import java.time.LocalDateTime;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

/**
 * 북마크한 리뷰 목록의 한 행(MyBatis 매핑). weight 는 채우지 않는다. FUNC-MYP-005
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@SuperBuilder
public class ReviewBookmarkRow extends ReviewListRow {

	/** DB 벽시계(KST) */
	private LocalDateTime bookmarkedAt;

}
