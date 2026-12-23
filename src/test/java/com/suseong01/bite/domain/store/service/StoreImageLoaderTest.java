package com.suseong01.bite.domain.store.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.suseong01.bite.domain.store.dto.StoreImageTarget;

/** FUNC-STORE-008 가게 카드 대표사진: 동시 조회, 대기 시간, 중복·하루 한도. */
class StoreImageLoaderTest {

	private static final String IMAGE = "https://img.test/1.jpg";

	private StoreImageService imageService;
	private ExecutorService threads;

	@BeforeEach
	void setUp() {
		imageService = mock(StoreImageService.class);
		when(imageService.needsLookup(any())).thenReturn(true);
		threads = Executors.newFixedThreadPool(4);
	}

	@AfterEach
	void tearDown() {
		threads.shutdownNow();
	}

	private StoreImageLoader loader(Executor executor, Duration wait, int dailyLimit) {
		return new StoreImageLoader(imageService, new StoreTourApiProperties("test-key", "https://api.test",
			Duration.ofSeconds(1), Duration.ofSeconds(2), 50, wait, dailyLimit), executor);
	}

	private StoreImageLoader loader() {
		return loader(threads, Duration.ofSeconds(5), 100);
	}

	private static StoreImageTarget target(long id) {
		return StoreImageTarget.builder().storeId(id).name("가게" + id).build();
	}

	@Test
	@DisplayName("저장된 사진은 그대로 쓰고, 조회할 가게만 불러 찾은 사진을 담는다")
	void storedAndLookedUp() {
		StoreImageTarget stored = StoreImageTarget.builder().storeId(1L).imageUrl("https://img.test/stored.jpg")
			.build();
		StoreImageTarget found = target(2L);
		StoreImageTarget notFound = target(3L);
		StoreImageTarget checked = target(4L);
		when(imageService.needsLookup(checked)).thenReturn(false);
		when(imageService.lookup(found)).thenReturn(IMAGE);

		Map<Long, String> images = loader().load(List.of(stored, found, notFound, checked));

		assertThat(images).containsOnly(Map.entry(1L, "https://img.test/stored.jpg"), Map.entry(2L, IMAGE));
		verify(imageService, never()).lookup(stored);
		verify(imageService, never()).lookup(checked);
	}

	@Test
	@DisplayName("대기 시간을 넘긴 가게는 빼고 응답하며, 조회 중인 가게는 다시 부르지 않는다")
	void timeoutAndNoDuplicateCall() throws InterruptedException {
		StoreImageTarget fast = target(1L);
		StoreImageTarget slow = target(2L);
		CountDownLatch release = new CountDownLatch(1);
		CountDownLatch done = new CountDownLatch(1);
		when(imageService.lookup(fast)).thenReturn(IMAGE);
		when(imageService.lookup(slow)).thenAnswer(inv -> {
			release.await();
			done.countDown();
			return IMAGE;
		});
		StoreImageLoader loader = loader(threads, Duration.ofMillis(200), 100);

		assertThat(loader.load(List.of(fast, slow))).containsOnlyKeys(1L);
		assertThat(loader.load(List.of(slow))).isEmpty();
		release.countDown();

		assertThat(done.await(5, TimeUnit.SECONDS)).isTrue();
		verify(imageService, times(1)).lookup(slow);
	}

	@Test
	@DisplayName("하루 한도를 넘으면 더 부르지 않는다")
	void dailyLimit() {
		StoreImageLoader loader = loader(Runnable::run, Duration.ofSeconds(1), 1);
		when(imageService.lookup(any())).thenReturn(IMAGE);

		assertThat(loader.load(List.of(target(1L), target(2L)))).containsOnlyKeys(1L);
		assertThat(loader.load(List.of(target(3L)))).isEmpty();
		verify(imageService, times(1)).lookup(any());
	}

	@Test
	@DisplayName("대기열이 거절하면 사진 없이 응답하고 한도를 쓰지 않으며, 다음 조회에서 다시 부른다")
	void rejected() {
		boolean[] full = {true};
		Executor executor = task -> {
			if (full[0]) {
				throw new RejectedExecutionException();
			}
			task.run();
		};
		StoreImageLoader loader = loader(executor, Duration.ofSeconds(1), 1);
		StoreImageTarget target = target(1L);
		when(imageService.lookup(target)).thenReturn(IMAGE);

		assertThat(loader.load(List.of(target))).isEmpty();
		full[0] = false;

		assertThat(loader.load(List.of(target))).containsEntry(1L, IMAGE);
	}
}
