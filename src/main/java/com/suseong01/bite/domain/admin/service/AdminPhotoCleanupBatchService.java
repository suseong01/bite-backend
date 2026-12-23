package com.suseong01.bite.domain.admin.service;

import java.time.LocalDateTime;

import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.admin.dto.AdminBatchJobName;
import com.suseong01.bite.domain.admin.dto.AdminBatchJobStart;
import com.suseong01.bite.domain.admin.dto.AdminBatchJobStatus;
import com.suseong01.bite.domain.admin.dto.AdminBatchTrigger;
import com.suseong01.bite.domain.admin.mapper.AdminBatchJobMapper;
import com.suseong01.bite.domain.review.dto.ReviewPhotoCleanupResult;
import com.suseong01.bite.domain.review.facade.ReviewFacade;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * 미연결 사진 정리(PHOTO_CLEANUP) 배치의 실행·이력 기록. 스케줄러 전용이라 수동 실행은 없다. FUNC-REVIEW-002, FUNC-ADMIN-004
 * 실제 삭제는 {@link ReviewFacade}가 하고, 여기서는 batch_job_history 기록만 맡는다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminPhotoCleanupBatchService {

	private final AdminScoreBatchService scoreBatchService;
	private final AdminBatchJobMapper adminBatchJobMapper;
	private final ReviewFacade reviewFacade;

	/** 이미 RUNNING 이면 건너뛴다. 정리 중 예외는 밖으로 던지지 않고 FAILED 로 남긴다 */
	public void run() {
		scoreBatchService.start(AdminBatchJobName.PHOTO_CLEANUP, AdminBatchTrigger.SCHEDULER)
			.ifPresent(this::execute);
	}

	private void execute(AdminBatchJobStart start) {
		try {
			ReviewPhotoCleanupResult result = reviewFacade.runPhotoCleanup();
			// 하나도 못 지우고 실패만 있으면 S3 권한·장애 문제다. 일부 실패는 다음 배치에서 다시 시도하므로 성공으로 둔다
			boolean allFailed = result.processedCount() == 0 && result.failedCount() > 0;
			finish(start, allFailed ? AdminBatchJobStatus.FAILED : AdminBatchJobStatus.SUCCESS, result.processedCount(),
				result.failedCount(),
				"미연결 사진 %d장 삭제, %d장 실패".formatted(result.processedCount(), result.failedCount()));
		} catch (Exception e) {
			log.error("PHOTO_CLEANUP 실패 jobId={}", start.jobId(), e);
			finish(start, AdminBatchJobStatus.FAILED, 0, 0, "정리 실패: " + e.getClass().getSimpleName());
		}
	}

	private void finish(AdminBatchJobStart start, AdminBatchJobStatus status, int processed, int failed,
		String message) {
		adminBatchJobMapper.finish(start.jobId(), status.name(), LocalDateTime.now(), processed, failed, message);
	}
}
