package com.suseong01.bite.domain.admin.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import com.suseong01.bite.domain.admin.dto.AdminBatchJobStart;
import com.suseong01.bite.domain.admin.dto.AdminBatchTrigger;
import com.suseong01.bite.domain.admin.exception.AdminErrorCode;
import com.suseong01.bite.domain.common.facade.CommonFacade;
import com.suseong01.bite.domain.store.dto.StoreSyncResult;
import com.suseong01.bite.domain.store.facade.StoreFacade;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalErrorCode;

/**
 * 가게 동기화 배치의 시작·중복 방지·결과 기록. FUNC-STORE-001, FUNC-ADMIN-005
 */
class AdminStoreSyncBatchServiceTest {

	private FakeAdminBatchJobMapper mapper;
	private StoreFacade storeFacade;
	private CommonFacade commonFacade;
	private AdminStoreSyncBatchService service;

	@BeforeEach
	void setUp() {
		mapper = new FakeAdminBatchJobMapper();
		storeFacade = mock(StoreFacade.class);
		commonFacade = mock(CommonFacade.class);
		service = new AdminStoreSyncBatchService(mapper, storeFacade, commonFacade,
			new AdminBatchProperties(Duration.ofHours(3)));
	}

	@Test
	@DisplayName("시작하면 triggered_by 가 기록된 RUNNING 행이 생긴다")
	void startCreatesRunningRow() {
		Optional<AdminBatchJobStart> start = service.start(AdminBatchTrigger.ADMIN);

		assertThat(start).isPresent();
		assertThat(mapper.jobs).hasSize(1);
		assertThat(mapper.jobs.get(0).status).isEqualTo("RUNNING");
		assertThat(mapper.jobs.get(0).triggeredBy).isEqualTo("ADMIN");
	}

	@Test
	@DisplayName("RUNNING 이면 수동 실행은 BATCH_RUNNING 으로 거절한다")
	void manualRejectedWhenRunning() {
		service.start(AdminBatchTrigger.SCHEDULER);

		assertThatThrownBy(() -> service.start(AdminBatchTrigger.ADMIN))
			.isInstanceOfSatisfying(BusinessException.class,
				e -> assertThat(e.getErrorCode()).isEqualTo(AdminErrorCode.BATCH_RUNNING));
		assertThat(mapper.jobs).hasSize(1);
	}

	@Test
	@DisplayName("RUNNING 이면 스케줄 실행은 건너뛴다")
	void schedulerSkippedWhenRunning() {
		service.start(AdminBatchTrigger.ADMIN);

		assertThat(service.start(AdminBatchTrigger.SCHEDULER)).isEmpty();
		assertThat(mapper.jobs).hasSize(1);
	}

	@Test
	@DisplayName("3시간 넘은 RUNNING 은 FAILED(시간 초과)로 정리되고 새로 시작된다")
	void staleRunningIsFailedAndNewStarts() {
		FakeAdminBatchJobMapper.Job stale = mapper.addJob("RUNNING", LocalDateTime.now().minusHours(4));

		Optional<AdminBatchJobStart> start = service.start(AdminBatchTrigger.ADMIN);

		assertThat(start).isPresent();
		assertThat(stale.status).isEqualTo("FAILED");
		assertThat(stale.message).isEqualTo("시간 초과");
		assertThat(mapper.jobs).hasSize(2);
	}

	@Test
	@DisplayName("3시간 안 된 RUNNING 은 그대로 둔다")
	void freshRunningKept() {
		FakeAdminBatchJobMapper.Job fresh = mapper.addJob("RUNNING", LocalDateTime.now().minusHours(2));

		assertThat(service.start(AdminBatchTrigger.SCHEDULER)).isEmpty();
		assertThat(fresh.status).isEqualTo("RUNNING");
	}

	@Test
	@DisplayName("성공하면 캐시를 비운 뒤 동기화하고 건수와 SUCCESS 를 기록한다")
	void executeSuccess() {
		when(storeFacade.syncStores(any())).thenReturn(new StoreSyncResult(10, 6, 4, 1, 2, 3));
		AdminBatchJobStart start = service.start(AdminBatchTrigger.SCHEDULER).orElseThrow();

		service.execute(start);

		InOrder order = inOrder(commonFacade, storeFacade);
		order.verify(commonFacade).refreshMasterData();
		order.verify(storeFacade).syncStores(any());
		FakeAdminBatchJobMapper.Job job = mapper.jobs.get(0);
		assertThat(job.status).isEqualTo("SUCCESS");
		assertThat(job.processedCnt).isEqualTo(10);
		assertThat(job.failedCnt).isEqualTo(2);
		assertThat(job.finishedAt).isNotNull();
		assertThat(job.message).isEqualTo("신규 6, 수정 4, 폐업 1, 건너뜀 3");
	}

	@Test
	@DisplayName("성공 이력이 없으면 전체 수신(null), 있으면 마지막 성공 시작 시각을 넘긴다")
	void lastSuccessAtPassedToSync() {
		when(storeFacade.syncStores(any())).thenReturn(StoreSyncResult.empty());

		service.execute(service.start(AdminBatchTrigger.SCHEDULER).orElseThrow());
		verify(storeFacade).syncStores(isNull());

		LocalDateTime lastStart = mapper.jobs.get(0).startedAt;
		mapper.addJob("FAILED", lastStart.plusHours(1)); // 실패한 이력은 기준이 되지 않는다
		service.execute(service.start(AdminBatchTrigger.SCHEDULER).orElseThrow());
		verify(storeFacade).syncStores(lastStart);
	}

	@Test
	@DisplayName("성공 이력이 없고 이미 적재된 가게가 있으면 그 원본 갱신 시각 최댓값을 기준으로 넘긴다")
	void baselineFromStoreWhenNoHistory() {
		LocalDateTime baseline = LocalDateTime.of(2026, 12, 11, 18, 21, 53);
		when(storeFacade.findLastSourceModifiedAt()).thenReturn(baseline);
		when(storeFacade.syncStores(any())).thenReturn(StoreSyncResult.empty());

		service.execute(service.start(AdminBatchTrigger.SCHEDULER).orElseThrow());

		verify(storeFacade).syncStores(baseline);
	}

	@Test
	@DisplayName("성공 이력이 있으면 가게 쪽 기준은 조회하지 않는다")
	void historyWinsOverStoreBaseline() {
		when(storeFacade.syncStores(any())).thenReturn(StoreSyncResult.empty());
		FakeAdminBatchJobMapper.Job done = mapper.addJob("SUCCESS", LocalDateTime.now().minusDays(1));

		service.execute(service.start(AdminBatchTrigger.SCHEDULER).orElseThrow());

		verify(storeFacade).syncStores(done.startedAt);
		verify(storeFacade, never()).findLastSourceModifiedAt();
	}

	@Test
	@DisplayName("동기화가 실패하면 FAILED 와 원인 코드가 남고 예외는 밖으로 나가지 않는다")
	void executeFailure() {
		when(storeFacade.syncStores(any())).thenThrow(new BusinessException(GlobalErrorCode.EXTERNAL_API_ERROR));
		AdminBatchJobStart start = service.start(AdminBatchTrigger.ADMIN).orElseThrow();

		service.execute(start);

		FakeAdminBatchJobMapper.Job job = mapper.jobs.get(0);
		assertThat(job.status).isEqualTo("FAILED");
		assertThat(job.message).isEqualTo("동기화 실패: EXTERNAL_API_ERROR");
		assertThat(job.finishedAt).isNotNull();
	}

	@Test
	@DisplayName("예기치 못한 예외의 메시지(URL 등)는 이력에 넣지 않고 클래스 이름만 남긴다")
	void failureMessageHidesDetail() {
		when(storeFacade.syncStores(any()))
			.thenThrow(new IllegalStateException("https://apis.data.go.kr/x?serviceKey=SECRET"));
		AdminBatchJobStart start = service.start(AdminBatchTrigger.ADMIN).orElseThrow();

		service.execute(start);

		assertThat(mapper.jobs.get(0).message).isEqualTo("동기화 실패: IllegalStateException");
	}
}
