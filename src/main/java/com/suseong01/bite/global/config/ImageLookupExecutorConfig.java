package com.suseong01.bite.global.config;

import java.util.concurrent.Executor;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * 목록 응답 중에 외부 사진을 동시에 조회하는 실행기. 대기열이 차면 거절하고, 부른 쪽이 다음 조회에서 다시 시도한다.
 * FUNC-STORE-008
 */
@Configuration
public class ImageLookupExecutorConfig {

	private static final int THREADS = 10;
	private static final int QUEUE_CAPACITY = 200;

	@Bean(name = "imageLookupExecutor")
	public Executor imageLookupExecutor() {
		ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
		executor.setCorePoolSize(THREADS);
		executor.setMaxPoolSize(THREADS);
		executor.setQueueCapacity(QUEUE_CAPACITY);
		executor.setAllowCoreThreadTimeOut(true);
		executor.setThreadNamePrefix("image-");
		executor.setWaitForTasksToCompleteOnShutdown(false);
		return executor;
	}
}
