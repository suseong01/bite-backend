package com.suseong01.bite.domain.review.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import com.suseong01.bite.domain.common.facade.CommonStorageFacade;
import com.suseong01.bite.domain.review.mapper.ReviewPhotoMapper;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalErrorCode;

/**
 * 미연결 사진 한 장 삭제. FUNC-REVIEW-002
 */
class ReviewPhotoCleanupWriterTest {

	private static final String KEY = "reviews/2026/12/a.jpg";

	private final ReviewPhotoMapper mapper = mock(ReviewPhotoMapper.class);
	private final CommonStorageFacade storageFacade = mock(CommonStorageFacade.class);
	private final ReviewPhotoCleanupWriter writer = new ReviewPhotoCleanupWriter(mapper, storageFacade);

	@Test
	@DisplayName("행을 잠그고 S3 객체를 먼저 지운 뒤 행을 지운다")
	void deletesObjectThenRow() {
		when(mapper.lockUnattachedImageKey(1L)).thenReturn(KEY);

		assertThat(writer.delete(1L)).isTrue();

		InOrder order = inOrder(mapper, storageFacade);
		order.verify(mapper).lockUnattachedImageKey(1L);
		order.verify(storageFacade).delete(KEY);
		order.verify(mapper).deleteUnattached(1L);
	}

	@Test
	@DisplayName("S3 삭제가 실패하면 행을 지우지 않는다")
	void keepsRowWhenStorageFails() {
		when(mapper.lockUnattachedImageKey(1L)).thenReturn(KEY);
		doThrow(new BusinessException(GlobalErrorCode.SERVICE_UNAVAILABLE)).when(storageFacade).delete(KEY);

		assertThatThrownBy(() -> writer.delete(1L)).isInstanceOf(BusinessException.class);

		verify(mapper, never()).deleteUnattached(any());
	}

	@Test
	@DisplayName("그사이 리뷰에 연결된 사진은 S3 도 행도 건드리지 않는다")
	void skipsAttached() {
		assertThat(writer.delete(1L)).isFalse();

		verify(storageFacade, never()).delete(any());
		verify(mapper, never()).deleteUnattached(any());
	}
}
