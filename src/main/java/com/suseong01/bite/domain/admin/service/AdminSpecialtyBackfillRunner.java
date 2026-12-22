package com.suseong01.bite.domain.admin.service;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.stereotype.Component;

import com.suseong01.bite.domain.admin.dto.AdminBatchJobName;
import com.suseong01.bite.domain.admin.dto.AdminBatchTrigger;
import com.suseong01.bite.domain.store.dto.StoreSpecialtyBackfillMode;
import com.suseong01.bite.domain.store.dto.StoreSpecialtyBackfillRequest;
import com.suseong01.bite.domain.store.dto.StoreSpecialtyBackfillResult;
import com.suseong01.bite.domain.store.facade.StoreFacade;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * 서버를 {@code --bite-backend.specialty-backfill.mode=dry-run|apply|rollback} 으로 띄우면
 * 특화 카테고리 일괄 분류를 한 번 실행하고 종료한다. FUNC-COMMON-002
 * apply·rollback 은 batch_job_history 에 SPECIALTY_BACKFILL 로 남긴다. STORE_SYNC 이력은 건드리지 않는다.
 */
@Slf4j
@Component
@ConditionalOnExpression("'${bite-backend.specialty-backfill.mode:off}' != 'off'")
@RequiredArgsConstructor
public class AdminSpecialtyBackfillRunner implements ApplicationRunner {

	private final StoreFacade storeFacade;
	private final AdminScoreBatchService batchService;
	private final AdminSpecialtyBackfillProperties properties;
	private final ConfigurableApplicationContext context;

	@Override
	public void run(ApplicationArguments args) {
		int exitCode = execute() ? 0 : 1;
		System.exit(SpringApplication.exit(context, () -> exitCode));
	}

	/** @return 성공이면 true */
	boolean execute() {
		StoreSpecialtyBackfillRequest request = new StoreSpecialtyBackfillRequest(properties.mode(),
			properties.startAfterId(), properties.outputDir(), properties.rollbackFile(), properties.chunkSize());
		log.info("특화 일괄 분류 시작: {}", request);

		// dry-run 은 DB 에 아무것도 쓰지 않으므로 이력도 남기지 않는다
		if (properties.mode() == StoreSpecialtyBackfillMode.DRY_RUN) {
			report(storeFacade.backfillSpecialtyCategories(request));
			return true;
		}
		return batchService.start(AdminBatchJobName.SPECIALTY_BACKFILL, AdminBatchTrigger.ADMIN)
			.map(start -> batchService.execute(start, () -> {
				StoreSpecialtyBackfillResult result = storeFacade.backfillSpecialtyCategories(request);
				report(result);
				return new AdminScoreBatchService.JobOutcome(Math.toIntExact(result.changed()), result.summary());
			}))
			.orElse(false);
	}

	private void report(StoreSpecialtyBackfillResult result) {
		log.info("특화 일괄 분류 결과: {} (파일 {})", result.summary(), result.outputFile().toAbsolutePath());
	}
}
