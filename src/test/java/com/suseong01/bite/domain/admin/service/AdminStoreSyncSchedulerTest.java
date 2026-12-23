package com.suseong01.bite.domain.admin.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import com.suseong01.bite.domain.admin.dto.AdminBatchTrigger;
import com.suseong01.bite.domain.common.facade.CommonFacade;
import com.suseong01.bite.domain.store.dto.StoreSyncResult;
import com.suseong01.bite.domain.store.facade.StoreFacade;

/**
 * 매일 새벽 가게 동기화 스케줄러. FUNC-STORE-001
 */
class AdminStoreSyncSchedulerTest {

	private FakeAdminBatchJobMapper mapper;
	private StoreFacade storeFacade;
	private CommonFacade commonFacade;
	private AdminStoreSyncBatchService service;
	private AdminScoreBatchService scoreService;
	private AdminPhotoCleanupBatchService photoCleanupService;

	@BeforeEach
	void setUp() {
		mapper = new FakeAdminBatchJobMapper();
		storeFacade = mock(StoreFacade.class);
		commonFacade = mock(CommonFacade.class);
		service = new AdminStoreSyncBatchService(mapper, storeFacade, commonFacade,
			new AdminBatchProperties(Duration.ofHours(3)));
		scoreService = mock(AdminScoreBatchService.class);
		photoCleanupService = mock(AdminPhotoCleanupBatchService.class);
	}

	@Test
	@DisplayName("스케줄러는 RUNNING 이면 동기화를 호출하지 않는다")
	void schedulerSkipsSync() {
		service.start(AdminBatchTrigger.ADMIN);

		new AdminStoreSyncScheduler(service, scoreService, photoCleanupService).run();

		verify(storeFacade, never()).syncStores(any());
		verify(commonFacade, never()).refreshMasterData();
		verify(scoreService, never()).runChain(any());
	}

	@Test
	@DisplayName("스케줄러는 SCHEDULER 로 기록하고 동기화한다")
	void schedulerRuns() {
		when(storeFacade.syncStores(any())).thenReturn(StoreSyncResult.empty());

		new AdminStoreSyncScheduler(service, scoreService, photoCleanupService).run();

		assertThat(mapper.jobs.get(0).triggeredBy).isEqualTo("SCHEDULER");
		assertThat(mapper.jobs.get(0).status).isEqualTo("SUCCESS");
	}

	@Test
	@DisplayName("동기화가 성공하면 이어서 리뷰어 가중치·가게 평점 단계를 실행한다")
	void schedulerRunsScoreChainAfterSuccess() {
		when(storeFacade.syncStores(any())).thenReturn(StoreSyncResult.empty());

		new AdminStoreSyncScheduler(service, scoreService, photoCleanupService).run();

		verify(scoreService).runChain(AdminBatchTrigger.SCHEDULER);
	}

	@Test
	@DisplayName("동기화가 실패하면 뒤 단계를 실행하지 않는다")
	void schedulerSkipsScoreChainAfterFailure() {
		when(storeFacade.syncStores(any())).thenThrow(new IllegalStateException("boom"));

		new AdminStoreSyncScheduler(service, scoreService, photoCleanupService).run();

		assertThat(mapper.jobs.get(0).status).isEqualTo("FAILED");
		verify(scoreService, never()).runChain(any());
	}

	@Test
	@DisplayName("FUNC-COMMON-002: 랭킹까지 성공하면 마지막으로 특화 카테고리를 보정한다")
	void schedulerRunsSpecialtyAfterChain() {
		when(storeFacade.syncStores(any())).thenReturn(StoreSyncResult.empty());
		when(scoreService.runChain(AdminBatchTrigger.SCHEDULER)).thenReturn(true);

		new AdminStoreSyncScheduler(service, scoreService, photoCleanupService).run();

		verify(scoreService).runSpecialtyCategory();
	}

	@Test
	@DisplayName("앞 단계가 실패하면 특화 카테고리를 보정하지 않는다")
	void schedulerSkipsSpecialtyAfterChainFailure() {
		when(storeFacade.syncStores(any())).thenReturn(StoreSyncResult.empty());
		when(scoreService.runChain(AdminBatchTrigger.SCHEDULER)).thenReturn(false);

		new AdminStoreSyncScheduler(service, scoreService, photoCleanupService).run();

		verify(scoreService, never()).runSpecialtyCategory();
	}

	@Test
	@DisplayName("FUNC-REVIEW-002: 랭킹·특화 보정까지 끝난 뒤 미연결 사진을 정리한다")
	void schedulerRunsPhotoCleanupLast() {
		when(storeFacade.syncStores(any())).thenReturn(StoreSyncResult.empty());
		when(scoreService.runChain(AdminBatchTrigger.SCHEDULER)).thenReturn(true);

		new AdminStoreSyncScheduler(service, scoreService, photoCleanupService).run();

		InOrder order = inOrder(scoreService, photoCleanupService);
		order.verify(scoreService).runSpecialtyCategory();
		order.verify(photoCleanupService).run();
	}

	@Test
	@DisplayName("동기화가 실패해도 미연결 사진은 정리한다")
	void schedulerRunsPhotoCleanupAfterFailure() {
		when(storeFacade.syncStores(any())).thenThrow(new IllegalStateException("boom"));

		new AdminStoreSyncScheduler(service, scoreService, photoCleanupService).run();

		verify(photoCleanupService).run();
	}
}
