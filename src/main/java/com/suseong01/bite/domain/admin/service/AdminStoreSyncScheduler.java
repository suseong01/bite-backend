package com.suseong01.bite.domain.admin.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.suseong01.bite.domain.admin.dto.AdminBatchTrigger;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * 매일 새벽 가게 동기화를 실행한다. 시각은 bite-backend.batch.store-sync.cron(기본 02:00 KST). FUNC-STORE-001
 * 이미 RUNNING 이면 건너뛴다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AdminStoreSyncScheduler {

	private final AdminStoreSyncBatchService batchService;

	@Scheduled(cron = "${bite-backend.batch.store-sync.cron:0 0 2 * * *}", zone = "Asia/Seoul")
	public void run() {
		batchService.start(AdminBatchTrigger.SCHEDULER).ifPresent(batchService::execute);
	}
}
