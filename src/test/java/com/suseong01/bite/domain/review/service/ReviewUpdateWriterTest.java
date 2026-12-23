package com.suseong01.bite.domain.review.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import com.suseong01.bite.domain.review.dto.ReviewUpdateInput;
import com.suseong01.bite.domain.review.exception.ReviewErrorCode;
import com.suseong01.bite.domain.review.mapper.ReviewMapper;
import com.suseong01.bite.domain.review.mapper.ReviewPhotoMapper;
import com.suseong01.bite.global.exception.BusinessException;

/**
 * 리뷰 수정 저장 순서와 롤백 조건. FUNC-REVIEW-003
 * 트랜잭션 롤백 자체는 스프링이 하고, 여기서는 단계 순서와 예외를 던지는 조건을 본다. SQL 은 ReviewMapperTest 가 맡는다.
 */
class ReviewUpdateWriterTest {

	private static final long REVIEW_ID = 880L;
	private static final long ME = 7L;
	private static final long STORE_ID = 1024L;

	private ReviewMapper reviewMapper;
	private ReviewPhotoMapper photoMapper;
	private StoreScoreRefresher refresher;
	private ReviewUpdateWriter writer;

	@BeforeEach
	void setUp() {
		reviewMapper = mock(ReviewMapper.class);
		photoMapper = mock(ReviewPhotoMapper.class);
		refresher = mock(StoreScoreRefresher.class);
		when(reviewMapper.updateReview(anyLong(), anyLong(), any(), any(), any())).thenReturn(1);
		writer = new ReviewUpdateWriter(reviewMapper, photoMapper, refresher);
	}

	private ReviewUpdateInput input(List<String> menus, List<Long> photoIds) {
		return new ReviewUpdateInput(new BigDecimal("4.5"), "두 번째 방문도 만족", menus, 21, photoIds);
	}

	@Test
	@DisplayName("review UPDATE → 메뉴 교체 → 빠진 사진 삭제 → 순서 비우기 → 다시 매기기 → 가게 평점 갱신 순서로 저장하고 빠진 사진 키를 돌려준다")
	void writesInOrder() {
		List<Long> photoIds = List.of(7002L, 7001L);
		when(photoMapper.findImageKeysNotIn(REVIEW_ID, photoIds)).thenReturn(List.of("reviews/2026/12/gone.jpg"));
		when(photoMapper.reassign(REVIEW_ID, ME, STORE_ID, photoIds)).thenReturn(2);

		List<String> removed = writer.write(REVIEW_ID, ME, STORE_ID, input(List.of("시오라멘"), photoIds));

		assertThat(removed).containsExactly("reviews/2026/12/gone.jpg");
		InOrder order = inOrder(reviewMapper, photoMapper, refresher);
		order.verify(refresher).lock(STORE_ID);
		order.verify(reviewMapper).updateReview(REVIEW_ID, ME, new BigDecimal("4.5"), "두 번째 방문도 만족", 21);
		order.verify(reviewMapper).deleteMenus(REVIEW_ID);
		order.verify(reviewMapper).insertMenus(REVIEW_ID, List.of("시오라멘"));
		order.verify(photoMapper).findImageKeysNotIn(REVIEW_ID, photoIds);
		order.verify(photoMapper).deleteNotIn(REVIEW_ID, photoIds);
		order.verify(photoMapper).clearSortOrder(REVIEW_ID);
		order.verify(photoMapper).reassign(REVIEW_ID, ME, STORE_ID, photoIds);
		order.verify(refresher).refresh(STORE_ID);
	}

	@Test
	@DisplayName("메뉴·사진이 비어 있으면 메뉴 삽입과 사진 재배치를 건너뛰고 기존 메뉴·사진은 지운다")
	void emptyMenusAndPhotos() {
		when(photoMapper.findImageKeysNotIn(REVIEW_ID, List.of())).thenReturn(List.of("a.jpg", "b.jpg"));

		List<String> removed = writer.write(REVIEW_ID, ME, STORE_ID, input(List.of(), List.of()));

		assertThat(removed).containsExactly("a.jpg", "b.jpg");
		verify(reviewMapper).deleteMenus(REVIEW_ID);
		verify(reviewMapper, never()).insertMenus(anyLong(), anyList());
		verify(photoMapper).deleteNotIn(REVIEW_ID, List.of());
		verify(photoMapper, never()).reassign(anyLong(), anyLong(), anyLong(), anyList());
	}

	@Test
	@DisplayName("다시 매긴 사진 수가 photoIds 수와 다르면 PHOTO_NOT_FOUND 로 전체를 되돌린다")
	void reassignMismatch() {
		List<Long> photoIds = List.of(7002L, 7001L);
		when(photoMapper.reassign(REVIEW_ID, ME, STORE_ID, photoIds)).thenReturn(1);

		assertThatThrownBy(() -> writer.write(REVIEW_ID, ME, STORE_ID, input(List.of(), photoIds)))
			.isInstanceOf(BusinessException.class)
			.extracting(e -> ((BusinessException) e).getErrorCode())
			.isEqualTo(ReviewErrorCode.PHOTO_NOT_FOUND);
	}

	@Test
	@DisplayName("확인 뒤 리뷰가 사라져 UPDATE 가 0행이면 REVIEW_NOT_FOUND 이고 나머지는 건드리지 않는다")
	void reviewGone() {
		when(reviewMapper.updateReview(anyLong(), anyLong(), any(), any(), any())).thenReturn(0);

		assertThatThrownBy(() -> writer.write(REVIEW_ID, ME, STORE_ID, input(List.of("교자"), List.of(7001L))))
			.isInstanceOf(BusinessException.class)
			.extracting(e -> ((BusinessException) e).getErrorCode())
			.isEqualTo(ReviewErrorCode.REVIEW_NOT_FOUND);

		verify(reviewMapper, never()).deleteMenus(anyLong());
		verify(photoMapper, never()).deleteNotIn(anyLong(), anyList());
	}
}
