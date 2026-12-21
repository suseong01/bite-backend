package com.suseong01.bite.domain.admin.service;

import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.admin.dto.AdminBatchJobName;
import com.suseong01.bite.domain.admin.dto.AdminBatchJobRunRequest;
import com.suseong01.bite.domain.admin.dto.AdminBatchJobRunResponse;
import com.suseong01.bite.domain.admin.dto.AdminBatchJobStart;
import com.suseong01.bite.domain.admin.dto.AdminBatchJobStatus;
import com.suseong01.bite.domain.admin.dto.AdminBatchTrigger;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalErrorCode;

/**
 * 관리자 배치 수동 실행. API-ADMIN-001, FUNC-ADMIN-005
 * RUNNING 이력을 만들어 바로 응답하고, 실제 동기화는 배치 전용 실행기에서 비동기로 돌린다.
 * 이번 범위는 STORE_SYNC 뿐이다(다른 작업은 해당 배치 구현 이슈에서 추가).
 */
@Service
public class AdminBatchJobService {

	private static final ZoneId KST = ZoneId.of("Asia/Seoul");

	private final AdminStoreSyncBatchService storeSyncBatchService;
	private final Executor batchExecutor;

	public AdminBatchJobService(AdminStoreSyncBatchService storeSyncBatchService,
		@Qualifier("batchTaskExecutor") Executor batchExecutor) {
		this.storeSyncBatchService = storeSyncBatchService;
		this.batchExecutor = batchExecutor;
	}

	public AdminBatchJobRunResponse run(AdminBatchJobRunRequest request) {
		AdminBatchJobName jobName = validate(request);

		AdminBatchJobStart start = storeSyncBatchService.start(AdminBatchTrigger.ADMIN)
			.orElseThrow(() -> new IllegalStateException("수동 실행은 건너뛰지 않는다"));
		try {
			batchExecutor.execute(() -> storeSyncBatchService.execute(start));
		} catch (RejectedExecutionException e) {
			storeSyncBatchService.fail(start, "실행기가 요청을 받지 못했습니다");
			throw new BusinessException(GlobalErrorCode.SERVICE_UNAVAILABLE);
		}
		return new AdminBatchJobRunResponse(start.jobId(), jobName.name(), AdminBatchJobStatus.RUNNING,
			List.of(jobName.name()), start.startedAt().atZone(KST).toOffsetDateTime());
	}

	private AdminBatchJobName validate(AdminBatchJobRunRequest request) {
		if (request == null || request.jobName() == null || request.year() != null) {
			throw new BusinessException(GlobalErrorCode.INVALID_INPUT);
		}
		AdminBatchJobName jobName;
		try {
			jobName = AdminBatchJobName.valueOf(request.jobName());
		} catch (IllegalArgumentException e) {
			throw new BusinessException(GlobalErrorCode.INVALID_INPUT);
		}
		// REVIEWER_WEIGHT·STORE_SCORE 의 수동 실행(FUNC-ADMIN-004)은 별도 이슈. 지금은 스케줄러만 실행한다
		if (jobName != AdminBatchJobName.STORE_SYNC) {
			throw new BusinessException(GlobalErrorCode.INVALID_INPUT);
		}
		return jobName;
	}
}
