package com.suseong01.bite.global.config;

import java.util.concurrent.Executor;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * 관리자 수동 배치를 요청 스레드와 분리해 돌리는 실행기. 동시에 하나만 돌고 대기열은 작게 둔다.
 * 중복 실행 방지는 batch_job_history 의 RUNNING 행이 하므로 대기열은 거의 쓰이지 않는다. FUNC-ADMIN-005
 */
@Configuration
public class BatchExecutorConfig {

	@Bean(name = "batchTaskExecutor")
	public Executor batchTaskExecutor() {
		ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
		executor.setCorePoolSize(1);
		executor.setMaxPoolSize(1);
		executor.setQueueCapacity(2);
		executor.setThreadNamePrefix("batch-");
		executor.setWaitForTasksToCompleteOnShutdown(false);
		return executor;
	}
}
