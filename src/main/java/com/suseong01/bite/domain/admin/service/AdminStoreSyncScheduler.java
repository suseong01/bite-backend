package com.suseong01.bite.domain.admin.service;

import java.util.Optional;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.suseong01.bite.domain.admin.dto.AdminBatchJobStart;
import com.suseong01.bite.domain.admin.dto.AdminBatchTrigger;

import lombok.RequiredArgsConstructor;

/**
 * 매일 새벽 가게 동기화를 실행하고, 성공하면 이어서 리뷰어 가중치·가게 평점·랭킹을 계산한다.
 * 랭킹까지 성공하면 마지막으로 특화 카테고리를 리뷰 다수결로 보정한다(FUNC-COMMON-002).
 * 시각은 bite-backend.batch.store-sync.cron(기본 02:00 KST). FUNC-STORE-001, FUNC-RANKING-002, FUNC-RANKING-006, FUNC-RANKING-007
 * 이미 RUNNING 이면 건너뛰고, 동기화가 실패하면 뒤 단계는 실행하지 않는다(어제 계산 결과가 그대로 남는다).
 * 미연결 사진 정리(FUNC-REVIEW-002)는 앞 단계와 데이터가 무관하므로 결과와 상관없이 마지막에 항상 실행한다.
 */
@Component
@RequiredArgsConstructor
public class AdminStoreSyncScheduler {

	private final AdminStoreSyncBatchService batchService;
	private final AdminScoreBatchService scoreBatchService;
	private final AdminPhotoCleanupBatchService photoCleanupBatchService;

	@Scheduled(cron = "${bite-backend.batch.store-sync.cron:0 0 2 * * *}", zone = "Asia/Seoul")
	public void run() {
		Optional<AdminBatchJobStart> start = batchService.start(AdminBatchTrigger.SCHEDULER);
		if (start.isPresent() && batchService.execute(start.get())
			&& scoreBatchService.runChain(AdminBatchTrigger.SCHEDULER)) {
			scoreBatchService.runSpecialtyCategory();
		}
		photoCleanupBatchService.run();
	}
}
