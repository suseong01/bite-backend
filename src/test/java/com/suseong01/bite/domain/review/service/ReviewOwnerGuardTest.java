package com.suseong01.bite.domain.review.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.suseong01.bite.domain.review.dto.ReviewOwnerRow;
import com.suseong01.bite.domain.review.dto.ReviewStatus;
import com.suseong01.bite.domain.review.exception.ReviewErrorCode;
import com.suseong01.bite.domain.review.mapper.ReviewMapper;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.ErrorCode;
import com.suseong01.bite.global.exception.GlobalErrorCode;

/**
 * 수정·삭제 전 본인 확인. 없음·탈퇴·남의 숨김은 REVIEW_NOT_FOUND, 남의 공개는 FORBIDDEN, 숨김 내 리뷰는 통과. FUNC-REVIEW-003, FUNC-REVIEW-004
 */
class ReviewOwnerGuardTest {

	private static final long REVIEW_ID = 880L;
	private static final long ME = 7L;
	private static final long OTHER = 12L;

	private ReviewMapper reviewMapper;
	private ReviewOwnerGuard guard;

	@BeforeEach
	void setUp() {
		reviewMapper = mock(ReviewMapper.class);
		guard = new ReviewOwnerGuard(reviewMapper);
	}

	private void reviewIs(long authorId, ReviewStatus status, boolean withdrawn) {
		when(reviewMapper.findOwner(REVIEW_ID)).thenReturn(ReviewOwnerRow.builder()
			.reviewId(REVIEW_ID)
			.memberId(authorId)
			.storeId(1024L)
			.status(status)
			.memberWithdrawn(withdrawn)
			.build());
	}

	private void assertError(Long memberId, Long reviewId, ErrorCode expected) {
		assertThatThrownBy(() -> guard.requireOwned(memberId, reviewId))
			.isInstanceOf(BusinessException.class)
			.extracting(e -> ((BusinessException) e).getErrorCode())
			.isEqualTo(expected);
	}

	@Test
	@DisplayName("내 공개 리뷰는 통과한다")
	void ownVisible() {
		reviewIs(ME, ReviewStatus.VISIBLE, false);

		ReviewOwnerRow row = guard.requireOwned(ME, REVIEW_ID);

		assertThat(row.getMemberId()).isEqualTo(ME);
		assertThat(row.getStoreId()).isEqualTo(1024L);
	}

	@Test
	@DisplayName("숨김 처리된 내 리뷰도 통과한다")
	void ownHidden() {
		reviewIs(ME, ReviewStatus.HIDDEN, false);

		assertThat(guard.requireOwned(ME, REVIEW_ID).getStatus()).isEqualTo(ReviewStatus.HIDDEN);
	}

	@Test
	@DisplayName("남의 공개 리뷰는 FORBIDDEN 이다 (AC-REVIEW-003-01, AC-REVIEW-004-01)")
	void othersVisible() {
		reviewIs(OTHER, ReviewStatus.VISIBLE, false);

		assertError(ME, REVIEW_ID, GlobalErrorCode.FORBIDDEN);
	}

	@Test
	@DisplayName("남의 숨김 리뷰는 존재를 숨겨 REVIEW_NOT_FOUND 이다")
	void othersHidden() {
		reviewIs(OTHER, ReviewStatus.HIDDEN, false);

		assertError(ME, REVIEW_ID, ReviewErrorCode.REVIEW_NOT_FOUND);
	}

	@Test
	@DisplayName("탈퇴 회원의 리뷰는 REVIEW_NOT_FOUND 이다")
	void withdrawn() {
		reviewIs(OTHER, ReviewStatus.VISIBLE, true);

		assertError(ME, REVIEW_ID, ReviewErrorCode.REVIEW_NOT_FOUND);
	}

	@Test
	@DisplayName("없는 리뷰는 REVIEW_NOT_FOUND 이다")
	void missing() {
		when(reviewMapper.findOwner(REVIEW_ID)).thenReturn(null);

		assertError(ME, REVIEW_ID, ReviewErrorCode.REVIEW_NOT_FOUND);
	}

	@Test
	@DisplayName("reviewId 가 1 미만이면 INVALID_INPUT 이고 DB 를 부르지 않는다")
	void invalidReviewId() {
		assertError(ME, 0L, GlobalErrorCode.INVALID_INPUT);
		assertError(ME, -1L, GlobalErrorCode.INVALID_INPUT);

		verify(reviewMapper, never()).findOwner(anyLong());
	}
}
