package com.suseong01.bite.domain.admin.dto;

import java.time.LocalDateTime;

/**
 * 시작한 배치 이력(RUNNING) 정보. FUNC-ADMIN-005
 */
public record AdminBatchJobStart(Long jobId, AdminBatchJobName jobName, LocalDateTime startedAt) {

}
