package com.suseong01.bite.domain.admin.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.suseong01.bite.domain.ranking.facade.RankingFacade;
import com.suseong01.bite.domain.review.dto.ReviewPhotoCleanupResult;
import com.suseong01.bite.domain.review.facade.ReviewFacade;

/**
 * 미연결 사진 정리 배치의 이력 기록. FUNC-REVIEW-002
 */
class AdminPhotoCleanupBatchServiceTest {

	private FakeAdminBatchJobMapper mapper;
	private ReviewFacade reviewFacade;
	private AdminPhotoCleanupBatchService service;

	@BeforeEach
	void setUp() {
		mapper = new FakeAdminBatchJobMapper();
		reviewFacade = mock(ReviewFacade.class);
		AdminScoreBatchService scoreService = new AdminScoreBatchService(mapper, reviewFacade,
			mock(RankingFacade.class), new AdminBatchProperties(Duration.ofHours(3)));
		service = new AdminPhotoCleanupBatchService(scoreService, mapper, reviewFacade);
	}

	private void assertFinished(String status, int processed, int failed) {
		assertThat(mapper.jobs).singleElement().satisfies(job -> {
			assertThat(job.jobName).isEqualTo("PHOTO_CLEANUP");
			assertThat(job.triggeredBy).isEqualTo("SCHEDULER");
			assertThat(job.status).isEqualTo(status);
			assertThat(job.processedCnt).isEqualTo(processed);
			assertThat(job.failedCnt).isEqualTo(failed);
		});
	}

	@Test
	@DisplayName("일부만 실패하면 SUCCESS 이고 실패 건수를 남긴다")
	void partialFailureIsSuccess() {
		when(reviewFacade.runPhotoCleanup()).thenReturn(new ReviewPhotoCleanupResult(3, 1));
		service.run();
		assertFinished("SUCCESS", 3, 1);
	}

	@Test
	@DisplayName("지울 사진이 없으면 0건 SUCCESS")
	void nothingToDelete() {
		when(reviewFacade.runPhotoCleanup()).thenReturn(new ReviewPhotoCleanupResult(0, 0));
		service.run();
		assertFinished("SUCCESS", 0, 0);
	}

	@Test
	@DisplayName("전부 실패하면 FAILED")
	void allFailed() {
		when(reviewFacade.runPhotoCleanup()).thenReturn(new ReviewPhotoCleanupResult(0, 2));
		service.run();
		assertFinished("FAILED", 0, 2);
	}

	@Test
	@DisplayName("정리 중 예외는 밖으로 던지지 않고 FAILED 로 남긴다")
	void exceptionIsRecorded() {
		when(reviewFacade.runPhotoCleanup()).thenThrow(new IllegalStateException("boom"));
		service.run();
		assertFinished("FAILED", 0, 0);
	}

	@Test
	@DisplayName("이미 RUNNING 이면 건너뛴다")
	void skipsWhileRunning() {
		mapper.addJob("PHOTO_CLEANUP", "RUNNING", LocalDateTime.now());
		service.run();
		assertThat(mapper.jobs).hasSize(1);
		verify(reviewFacade, never()).runPhotoCleanup();
	}
}
