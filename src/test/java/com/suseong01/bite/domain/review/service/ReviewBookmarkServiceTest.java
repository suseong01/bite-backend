package com.suseong01.bite.domain.review.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.suseong01.bite.domain.review.exception.ReviewErrorCode;
import com.suseong01.bite.domain.review.mapper.ReviewBookmarkMapper;
import com.suseong01.bite.global.exception.BusinessException;

/**
 * 리뷰 북마크의 업무 규칙. FUNC-MYP-005
 */
class ReviewBookmarkServiceTest {

	private ReviewBookmarkMapper bookmarkMapper;
	private ReviewBookmarkService service;

	@BeforeEach
	void setUp() {
		bookmarkMapper = mock(ReviewBookmarkMapper.class);
		service = new ReviewBookmarkService(bookmarkMapper, mock(ReviewListValidator.class),
			mock(ReviewCardAssembler.class));
	}

	@Test
	@DisplayName("볼 수 없는 리뷰는 REVIEW_NOT_FOUND 이고 저장하지 않는다 (AC-MYP-005-03)")
	void notVisible() {
		assertThatThrownBy(() -> service.add(7L, 1L)).isInstanceOfSatisfying(BusinessException.class,
			e -> assertThat(e.getErrorCode()).isEqualTo(ReviewErrorCode.REVIEW_NOT_FOUND));
		verify(bookmarkMapper, never()).insert(anyLong(), anyLong());
	}

	@Test
	@DisplayName("북마크 시각에 +09:00 을 붙인다")
	void addReturnsKoreanTime() {
		when(bookmarkMapper.existsBookmarkable(1L)).thenReturn(true);
		when(bookmarkMapper.findCreatedAt(7L, 1L)).thenReturn(LocalDateTime.of(2026, 12, 10, 9, 30));

		assertThat(service.add(7L, 1L)).hasToString("2026-12-10T09:30+09:00");
	}

	@Test
	@DisplayName("해제는 리뷰를 확인하지 않고 지운다 (AC-MYP-005-02)")
	void remove() {
		service.remove(7L, 1L);

		verify(bookmarkMapper).delete(7L, 1L);
		verify(bookmarkMapper, never()).existsBookmarkable(anyLong());
	}
}
