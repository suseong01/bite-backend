package com.suseong01.bite.domain.admin.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.nio.file.Path;
import java.time.Duration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.suseong01.bite.domain.admin.dto.AdminBatchJobInsertRow;
import com.suseong01.bite.domain.admin.mapper.AdminBatchJobMapper;
import com.suseong01.bite.domain.store.dto.StoreSpecialtyBackfillMode;
import com.suseong01.bite.domain.store.dto.StoreSpecialtyBackfillResult;
import com.suseong01.bite.domain.store.facade.StoreFacade;

/**
 * 특화 카테고리 일괄 분류 실행과 이력. FUNC-COMMON-002, FUNC-ADMIN-005
 */
class AdminSpecialtyBackfillRunnerTest {

	private final AdminBatchJobMapper jobMapper = mock(AdminBatchJobMapper.class);
	private final StoreFacade storeFacade = mock(StoreFacade.class);
	private final AdminScoreBatchService batchService = new AdminScoreBatchService(jobMapper, null, null,
		new AdminBatchProperties(Duration.ofHours(3)));

	@BeforeEach
	void setUp() {
		when(storeFacade.backfillSpecialtyCategories(any())).thenReturn(
			new StoreSpecialtyBackfillResult(10, 4, 4, 0, 0, 0, 0, 10, Path.of("result.csv")));
	}

	private boolean execute(StoreSpecialtyBackfillMode mode) {
		AdminSpecialtyBackfillProperties properties =
			new AdminSpecialtyBackfillProperties(mode, 0, Path.of("out"), null, 1000);
		return new AdminSpecialtyBackfillRunner(storeFacade, batchService, properties, null).execute();
	}

	@Test
	@DisplayName("dry-run 은 batch_job_history 에도 쓰지 않는다")
	void dryRunLeavesNoHistory() {
		assertThat(execute(StoreSpecialtyBackfillMode.DRY_RUN)).isTrue();

		verifyNoInteractions(jobMapper);
	}

	@Test
	@DisplayName("apply 는 SPECIALTY_BACKFILL 이력을 SUCCESS 로 남긴다")
	void applyRecordsHistory() {
		assertThat(execute(StoreSpecialtyBackfillMode.APPLY)).isTrue();

		verify(jobMapper).insertRunning(any(AdminBatchJobInsertRow.class));
		verify(jobMapper).finish(any(), eq("SUCCESS"), any(), eq(4), eq(0), any());
	}

	@Test
	@DisplayName("실패하면 FAILED 로 남기고 실패를 알린다")
	void failureRecordsHistory() {
		when(storeFacade.backfillSpecialtyCategories(any())).thenThrow(new IllegalStateException("boom"));

		assertThat(execute(StoreSpecialtyBackfillMode.APPLY)).isFalse();

		verify(jobMapper).finish(any(), eq("FAILED"), any(), eq(0), eq(0), any());
	}

	@Test
	@DisplayName("이미 RUNNING 이면 실행하지 않는다")
	void refusesWhenRunning() {
		when(jobMapper.existsRunning("SPECIALTY_BACKFILL")).thenReturn(true);

		try {
			execute(StoreSpecialtyBackfillMode.APPLY);
		} catch (RuntimeException expected) {
			// ADMIN 트리거는 BATCH_RUNNING 으로 거절한다
		}

		verify(storeFacade, never()).backfillSpecialtyCategories(any());
	}
}
