package com.suseong01.bite.domain.admin.service;

import java.time.LocalDate;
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
import com.suseong01.bite.domain.admin.exception.AdminErrorCode;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalErrorCode;

/**
 * 관리자 배치 수동 실행. API-ADMIN-001, FUNC-ADMIN-004, FUNC-ADMIN-005
 * RUNNING 이력을 만들어 바로 응답하고, 실제 처리는 배치 전용 실행기에서 비동기로 돌린다.
 * 지금은 STORE_SYNC 와 BITE100 만 지원한다(다른 작업은 해당 배치 구현 이슈에서 추가).
 */
@Service
public class AdminBatchJobService {

	private static final ZoneId KST = ZoneId.of("Asia/Seoul");

	private final AdminStoreSyncBatchService storeSyncBatchService;
	private final AdminBite100BatchService bite100BatchService;
	private final Executor batchExecutor;

	public AdminBatchJobService(AdminStoreSyncBatchService storeSyncBatchService,
		AdminBite100BatchService bite100BatchService, @Qualifier("batchTaskExecutor") Executor batchExecutor) {
		this.storeSyncBatchService = storeSyncBatchService;
		this.bite100BatchService = bite100BatchService;
		this.batchExecutor = batchExecutor;
	}

	public AdminBatchJobRunResponse run(AdminBatchJobRunRequest request) {
		AdminBatchJobName jobName = validate(request);
		return jobName == AdminBatchJobName.BITE100 ? runBite100(request.year()) : runStoreSync();
	}

	private AdminBatchJobRunResponse runStoreSync() {
		AdminBatchJobStart start = storeSyncBatchService.start(AdminBatchTrigger.ADMIN)
			.orElseThrow(() -> new IllegalStateException("수동 실행은 건너뛰지 않는다"));
		try {
			batchExecutor.execute(() -> storeSyncBatchService.execute(start));
		} catch (RejectedExecutionException e) {
			storeSyncBatchService.fail(start, "실행기가 요청을 받지 못했습니다");
			throw new BusinessException(GlobalErrorCode.SERVICE_UNAVAILABLE);
		}
		return toResponse(start);
	}

	private AdminBatchJobRunResponse runBite100(int year) {
		if (bite100BatchService.isSelected(year)) {
			throw new BusinessException(AdminErrorCode.BITE100_ALREADY_SELECTED);
		}
		AdminBatchJobStart start = bite100BatchService.start(AdminBatchTrigger.ADMIN)
			.orElseThrow(() -> new IllegalStateException("수동 실행은 건너뛰지 않는다"));
		try {
			batchExecutor.execute(() -> bite100BatchService.execute(start, year));
		} catch (RejectedExecutionException e) {
			bite100BatchService.fail(start, "실행기가 요청을 받지 못했습니다");
			throw new BusinessException(GlobalErrorCode.SERVICE_UNAVAILABLE);
		}
		return toResponse(start);
	}

	private AdminBatchJobRunResponse toResponse(AdminBatchJobStart start) {
		String jobName = start.jobName().name();
		return new AdminBatchJobRunResponse(start.jobId(), jobName, AdminBatchJobStatus.RUNNING,
			List.of(jobName), start.startedAt().atZone(KST).toOffsetDateTime());
	}

	private AdminBatchJobName validate(AdminBatchJobRunRequest request) {
		if (request == null || request.jobName() == null) {
			throw new BusinessException(GlobalErrorCode.INVALID_INPUT);
		}
		AdminBatchJobName jobName;
		try {
			jobName = AdminBatchJobName.valueOf(request.jobName());
		} catch (IllegalArgumentException e) {
			throw new BusinessException(GlobalErrorCode.INVALID_INPUT);
		}
		// REVIEWER_WEIGHT·STORE_SCORE·RANKING 의 수동 실행(FUNC-ADMIN-004)은 별도 이슈. 지금은 스케줄러만 실행한다
		boolean supported = switch (jobName) {
			case STORE_SYNC -> request.year() == null;
			case BITE100 -> isSelectableYear(request.year());
			default -> false;
		};
		if (!supported) {
			throw new BusinessException(GlobalErrorCode.INVALID_INPUT);
		}
		return jobName;
	}

	/** 선정할 수 있는 연도는 실행 시점(KST)의 올해와 작년뿐이다. FUNC-AWARD-001 */
	private boolean isSelectableYear(Integer year) {
		int currentYear = LocalDate.now(KST).getYear();
		return year != null && (year == currentYear || year == currentYear - 1);
	}
}
