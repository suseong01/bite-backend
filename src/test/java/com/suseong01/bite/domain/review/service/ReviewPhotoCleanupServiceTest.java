package com.suseong01.bite.domain.review.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.stream.LongStream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.suseong01.bite.domain.review.dto.ReviewPhotoCleanupResult;
import com.suseong01.bite.domain.review.mapper.ReviewPhotoMapper;

/**
 * 미연결 사진 정리의 묶음 처리와 실패 처리. FUNC-REVIEW-002, AC-REVIEW-002-05
 */
class ReviewPhotoCleanupServiceTest {

	private static final int CHUNK = ReviewPhotoCleanupService.CHUNK_SIZE;

	private final ReviewPhotoMapper mapper = mock(ReviewPhotoMapper.class);
	private final ReviewPhotoCleanupWriter writer = mock(ReviewPhotoCleanupWriter.class);
	private final ReviewPhotoCleanupService service = new ReviewPhotoCleanupService(mapper, writer);

	private static List<Long> ids(long from, long to) {
		return LongStream.rangeClosed(from, to).boxed().toList();
	}

	@Test
	@DisplayName("마지막 id 다음부터 이어서 끝까지 지운다")
	void processesAllChunks() {
		when(mapper.findExpiredUnattachedIds(0L, CHUNK)).thenReturn(ids(1, CHUNK));
		when(mapper.findExpiredUnattachedIds((long)CHUNK, CHUNK)).thenReturn(ids(CHUNK + 1, CHUNK + 5));
		when(writer.delete(any())).thenReturn(true);

		assertThat(service.run()).isEqualTo(new ReviewPhotoCleanupResult(CHUNK + 5, 0));
	}

	@Test
	@DisplayName("한 장이 실패해도 나머지를 지우고, 건너뛴 사진은 세지 않는다")
	void continuesAfterFailure() {
		when(mapper.findExpiredUnattachedIds(0L, CHUNK)).thenReturn(List.of(1L, 2L, 3L));
		when(writer.delete(1L)).thenThrow(new IllegalStateException("boom"));
		when(writer.delete(2L)).thenReturn(false);
		when(writer.delete(3L)).thenReturn(true);

		assertThat(service.run()).isEqualTo(new ReviewPhotoCleanupResult(1, 1));
	}

	@Test
	@DisplayName("한 묶음이 전부 실패하면 다음 묶음을 시도하지 않는다")
	void abortsWhenWholeChunkFails() {
		when(mapper.findExpiredUnattachedIds(any(), anyInt())).thenReturn(ids(1, CHUNK));
		when(writer.delete(any())).thenThrow(new IllegalStateException("boom"));

		assertThat(service.run()).isEqualTo(new ReviewPhotoCleanupResult(0, CHUNK));
		verify(mapper, never()).findExpiredUnattachedIds((long)CHUNK, CHUNK);
	}
}
