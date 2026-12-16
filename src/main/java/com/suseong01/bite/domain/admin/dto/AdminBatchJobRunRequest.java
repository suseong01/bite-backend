package com.suseong01.bite.domain.admin.dto;

/**
 * 배치 수동 실행 요청. API-ADMIN-001
 *
 * @param jobName 실행할 작업(이번 범위는 STORE_SYNC)
 * @param year BITE100 전용. STORE_SYNC 에는 보내면 안 된다
 */
public record AdminBatchJobRunRequest(String jobName, Integer year) {

}
