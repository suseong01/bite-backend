package com.suseong01.bite.domain.review.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import com.suseong01.bite.domain.common.facade.CommonStorageFacade;
import com.suseong01.bite.domain.review.dto.ReviewOwnerRow;
import com.suseong01.bite.domain.review.dto.ReviewStatus;
import com.suseong01.bite.domain.review.exception.ReviewErrorCode;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalErrorCode;

/**
 * 리뷰 삭제 서비스. 본인 확인 후에만 지우고, 삭제가 끝난 뒤 S3 객체를 지우며, 제재 여부는 보지 않는다. FUNC-REVIEW-004
 * 가드·라이터는 mock 이다. 가드 분기는 ReviewOwnerGuardTest, CASCADE 는 ReviewMapperTest 가 맡는다.
 */
class ReviewDeleteServiceTest {

	private static final long REVIEW_ID = 880L;
	private static final long ME = 7L;
	private static final long STORE_ID = 1024L;

	private ReviewOwnerGuard guard;
	private ReviewDeleteWriter writer;
	private CommonStorageFacade storageFacade;
	private ReviewDeleteService service;

	@BeforeEach
	void setUp() {
		guard = mock(ReviewOwnerGuard.class);
		writer = mock(ReviewDeleteWriter.class);
		storageFacade = mock(CommonStorageFacade.class);
		service = new ReviewDeleteService(guard, writer, storageFacade);
		when(guard.requireOwned(ME, REVIEW_ID)).thenReturn(ReviewOwnerRow.builder()
			.reviewId(REVIEW_ID).memberId(ME).storeId(STORE_ID).status(ReviewStatus.VISIBLE).build());
	}

	@Test
	@DisplayName("본인 확인 → 삭제 → 삭제 후 사진 S3 객체 삭제 순서로 진행한다 (AC-REVIEW-004-03)")
	void deletesInOrder() {
		List<String> keys = List.of("reviews/2026/12/a.jpg", "reviews/2026/12/b.png");
		when(writer.delete(REVIEW_ID, ME, STORE_ID)).thenReturn(keys);

		service.delete(ME, REVIEW_ID);

		InOrder order = inOrder(guard, writer, storageFacade);
		order.verify(guard).requireOwned(ME, REVIEW_ID);
		order.verify(writer).delete(REVIEW_ID, ME, STORE_ID);
		order.verify(storageFacade).deleteQuietly(keys);
	}

	@Test
	@DisplayName("사진이 없으면 S3 삭제를 부르지 않는다")
	void noPhotos() {
		when(writer.delete(REVIEW_ID, ME, STORE_ID)).thenReturn(List.of());

		service.delete(ME, REVIEW_ID);

		verifyNoInteractions(storageFacade);
	}

	@Test
	@DisplayName("남의 공개 리뷰(FORBIDDEN)·없는 리뷰는 아무것도 지우지 않는다 (AC-REVIEW-004-01)")
	void notOwned() {
		doThrow(new BusinessException(GlobalErrorCode.FORBIDDEN)).when(guard).requireOwned(ME, REVIEW_ID);

		assertThatThrownBy(() -> service.delete(ME, REVIEW_ID)).isInstanceOf(BusinessException.class);

		verify(writer, never()).delete(any(), any(), any());
		verifyNoInteractions(storageFacade);
	}

	@Test
	@DisplayName("삭제가 실패(동시 삭제)하면 S3 객체를 지우지 않고 REVIEW_NOT_FOUND 가 그대로 나간다")
	void writerFails() {
		when(writer.delete(REVIEW_ID, ME, STORE_ID)).thenThrow(new BusinessException(ReviewErrorCode.REVIEW_NOT_FOUND));

		assertThatThrownBy(() -> service.delete(ME, REVIEW_ID))
			.isInstanceOf(BusinessException.class)
			.extracting(e -> ((BusinessException) e).getErrorCode())
			.isEqualTo(ReviewErrorCode.REVIEW_NOT_FOUND);

		verifyNoInteractions(storageFacade);
	}

	@Test
	@DisplayName("숨김 처리된 내 리뷰도 지운다. 제재 여부는 보지 않는다 (AC-REVIEW-004-05)")
	void hiddenOwnReviewCanBeDeleted() {
		// 서비스는 MemberSanctionChecker 를 쓰지 않으므로 제재 중인 회원도 같은 경로로 지워진다
		when(guard.requireOwned(ME, REVIEW_ID)).thenReturn(ReviewOwnerRow.builder()
			.reviewId(REVIEW_ID).memberId(ME).storeId(STORE_ID).status(ReviewStatus.HIDDEN).build());
		when(writer.delete(REVIEW_ID, ME, STORE_ID)).thenReturn(List.of());

		service.delete(ME, REVIEW_ID);

		verify(writer).delete(REVIEW_ID, ME, STORE_ID);
	}
}
