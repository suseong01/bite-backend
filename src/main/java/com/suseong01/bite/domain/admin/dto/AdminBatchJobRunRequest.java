package com.suseong01.bite.domain.admin.dto;

/**
 * 배치 수동 실행 요청. API-ADMIN-001
 *
 * @param jobName 실행할 작업(STORE_SYNC, BITE100)
 * @param year BITE100 전용(올해 또는 작년). 다른 작업에는 보내면 안 된다
 */
public record AdminBatchJobRunRequest(String jobName, Integer year) {

}
