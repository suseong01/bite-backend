package com.suseong01.bite.domain.admin.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.suseong01.bite.domain.admin.dto.AdminBatchTrigger;
import com.suseong01.bite.domain.review.dto.ReviewScoreBatchResult;
import com.suseong01.bite.domain.review.facade.ReviewFacade;

/**
 * 리뷰어 가중치·가게 평점 배치의 이력 기록과 연쇄 실행. FUNC-RANKING-006, FUNC-RANKING-007, FUNC-ADMIN-004
 */
class AdminScoreBatchServiceTest {

	private FakeAdminBatchJobMapper mapper;
	private ReviewFacade reviewFacade;
	private AdminScoreBatchService service;

	@BeforeEach
	void setUp() {
		mapper = new FakeAdminBatchJobMapper();
		reviewFacade = mock(ReviewFacade.class);
		service = new AdminScoreBatchService(mapper, reviewFacade, new AdminBatchProperties(Duration.ofHours(3)));
	}

	@Test
	@DisplayName("REVIEWER_WEIGHT → STORE_SCORE 순서로 실행하고 둘 다 SUCCESS 로 기록한다")
	void runsBothInOrder() {
		when(reviewFacade.runReviewerWeight()).thenReturn(new ReviewScoreBatchResult(10, "리뷰어 3명, 리뷰 10건"));
		when(reviewFacade.runStoreScore()).thenReturn(new ReviewScoreBatchResult(4, "가게 4곳"));

		service.runChain(AdminBatchTrigger.SCHEDULER);

		assertThat(mapper.jobs).hasSize(2);
		assertThat(mapper.jobs.get(0).jobName).isEqualTo("REVIEWER_WEIGHT");
		assertThat(mapper.jobs.get(0).status).isEqualTo("SUCCESS");
		assertThat(mapper.jobs.get(0).triggeredBy).isEqualTo("SCHEDULER");
		assertThat(mapper.jobs.get(0).processedCnt).isEqualTo(10);
		assertThat(mapper.jobs.get(1).jobName).isEqualTo("STORE_SCORE");
		assertThat(mapper.jobs.get(1).status).isEqualTo("SUCCESS");
		assertThat(mapper.jobs.get(1).message).isEqualTo("가게 4곳");
	}

	@Test
	@DisplayName("리뷰어 가중치가 실패하면 FAILED 로 남기고 가게 평점 이력은 만들지 않는다")
	void stopsAfterFailure() {
		when(reviewFacade.runReviewerWeight()).thenThrow(new IllegalStateException("boom"));

		service.runChain(AdminBatchTrigger.SCHEDULER);

		assertThat(mapper.jobs).hasSize(1);
		assertThat(mapper.jobs.get(0).status).isEqualTo("FAILED");
		assertThat(mapper.jobs.get(0).message).contains("IllegalStateException");
		verify(reviewFacade, never()).runStoreScore();
	}

	@Test
	@DisplayName("이미 RUNNING 이면 스케줄 실행은 건너뛴다")
	void skipsWhenRunning() {
		FakeAdminBatchJobMapper.Job running = mapper.addJob("REVIEWER_WEIGHT", "RUNNING", LocalDateTime.now());

		service.runChain(AdminBatchTrigger.SCHEDULER);

		assertThat(mapper.jobs).containsExactly(running);
		verify(reviewFacade, never()).runReviewerWeight();
		verify(reviewFacade, never()).runStoreScore();
	}

	@Test
	@DisplayName("3시간보다 오래된 RUNNING 은 FAILED 로 정리하고 새로 실행한다")
	void cleansStaleRunning() {
		FakeAdminBatchJobMapper.Job stale = mapper.addJob("REVIEWER_WEIGHT", "RUNNING",
			LocalDateTime.now().minusHours(4));
		when(reviewFacade.runReviewerWeight()).thenReturn(new ReviewScoreBatchResult(0, "리뷰어 0명, 리뷰 0건"));
		when(reviewFacade.runStoreScore()).thenReturn(new ReviewScoreBatchResult(0, "가게 0곳"));

		service.runChain(AdminBatchTrigger.SCHEDULER);

		assertThat(stale.status).isEqualTo("FAILED");
		assertThat(stale.message).isEqualTo("시간 초과");
		assertThat(mapper.jobs).hasSize(3);
	}

	@Test
	@DisplayName("수동 실행(ADMIN)은 RUNNING 이면 BATCH_RUNNING 으로 거절한다")
	void adminRejectedWhenRunning() {
		mapper.addJob("STORE_SCORE", "RUNNING", LocalDateTime.now());

		assertThatThrownBy(() -> service.start(com.suseong01.bite.domain.admin.dto.AdminBatchJobName.STORE_SCORE,
			AdminBatchTrigger.ADMIN)).isInstanceOf(com.suseong01.bite.global.exception.BusinessException.class);
	}
}
