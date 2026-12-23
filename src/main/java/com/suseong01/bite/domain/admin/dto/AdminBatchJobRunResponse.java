package com.suseong01.bite.domain.admin.dto;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * 배치 수동 실행 응답. API-ADMIN-001
 *
 * @param jobId 첫 작업의 실행 이력 ID
 * @param jobName 요청한 작업
 * @param status 항상 RUNNING
 * @param chain 이어서 실행될 작업 이름(요청 작업 포함)
 * @param startedAt 시작 시각(+09:00)
 */
public record AdminBatchJobRunResponse(Long jobId, String jobName, AdminBatchJobStatus status, List<String> chain,
	OffsetDateTime startedAt) {

}
