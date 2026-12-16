package com.suseong01.bite.domain.admin.service;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotNull;

/**
 * 배치 설정. application.yml 의 bite-backend.batch.* 를 담는다. FUNC-STORE-001, FUNC-ADMIN-005
 * 스케줄 시각(store-sync.cron)은 {@link AdminStoreSyncScheduler} 의 @Scheduled 가 직접 읽는다.
 *
 * @param staleRunningTimeout 이 시간보다 오래된 RUNNING 은 FAILED(시간 초과)로 정리한다(기본 3시간)
 */
@Validated
@ConfigurationProperties(prefix = "bite-backend.batch")
public record AdminBatchProperties(@NotNull Duration staleRunningTimeout) {

}
