package com.suseong01.bite.domain.store.service;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.store.dto.StoreImageTarget;

import lombok.extern.slf4j.Slf4j;

/**
 * 가게 카드 여러 장의 대표사진. 조회하지 않은 가게는 TourAPI 를 동시에 부르고 정한 시간까지만 기다린다. FUNC-STORE-008
 * 시간 안에 끝나지 않은 조회는 마저 실행해 저장하므로 다음 조회에서 보인다.
 * 같은 가게는 동시에 한 번만 부르고, 카드가 쓰는 호출은 하루 한도를 둬 상세 조회 몫을 남긴다(서버 메모리에서 센다).
 */
@Slf4j
@Service
public class StoreImageLoader {

	private static final ZoneId KST = ZoneId.of("Asia/Seoul");

	private final StoreImageService imageService;
	private final StoreTourApiProperties properties;
	private final Executor executor;
	/** 조회 중인 가게. 값은 조회가 끝나면 사진 URL(없으면 null)로 완료된다 */
	private final Map<Long, CompletableFuture<String>> inFlight = new ConcurrentHashMap<>();

	private LocalDate countDate;
	private int count;

	public StoreImageLoader(StoreImageService imageService, StoreTourApiProperties properties,
		@Qualifier("imageLookupExecutor") Executor executor) {
		this.imageService = imageService;
		this.properties = properties;
		this.executor = executor;
	}

	/**
	 * @param targets 리뷰 사진이 없는 가게들
	 * @return 가게 ID 별 대표사진 URL. 없거나 시간 안에 가져오지 못한 가게는 빠진다
	 */
	public Map<Long, String> load(List<StoreImageTarget> targets) {
		Map<Long, String> images = new HashMap<>();
		Map<Long, CompletableFuture<String>> pending = new LinkedHashMap<>();
		for (StoreImageTarget target : targets) {
			if (target.getImageUrl() != null) {
				images.put(target.getStoreId(), target.getImageUrl());
			} else if (imageService.needsLookup(target)) {
				CompletableFuture<String> lookup = submit(target);
				if (lookup != null) {
					pending.put(target.getStoreId(), lookup);
				}
			}
		}
		await(pending);
		pending.forEach((storeId, lookup) -> {
			String imageUrl = lookup.getNow(null);
			if (imageUrl != null) {
				images.put(storeId, imageUrl);
			}
		});
		return images;
	}

	/** @return 조회 결과를 받을 future. 하루 한도를 다 썼거나 대기열이 차면 null */
	private CompletableFuture<String> submit(StoreImageTarget target) {
		CompletableFuture<String> created = new CompletableFuture<>();
		CompletableFuture<String> running = inFlight.putIfAbsent(target.getStoreId(), created);
		if (running != null) {
			return running;
		}
		if (!acquire()) {
			finish(target.getStoreId(), created);
			return null;
		}
		try {
			executor.execute(() -> {
				try {
					created.complete(imageService.lookup(target));
				} finally {
					finish(target.getStoreId(), created);
				}
			});
		} catch (RejectedExecutionException e) {
			release();
			finish(target.getStoreId(), created);
			return null;
		}
		return created;
	}

	/** 조회 중 표시를 지운다. 이미 결과가 있으면 그대로 두고, 없으면 null 로 끝내 기다리는 요청을 풀어 준다 */
	private void finish(Long storeId, CompletableFuture<String> lookup) {
		inFlight.remove(storeId, lookup);
		lookup.complete(null);
	}

	private void await(Map<Long, CompletableFuture<String>> pending) {
		if (pending.isEmpty()) {
			return;
		}
		try {
			CompletableFuture.allOf(pending.values().toArray(CompletableFuture[]::new))
				.get(properties.cardWaitTimeout().toMillis(), TimeUnit.MILLISECONDS);
		} catch (TimeoutException e) {
			log.debug("대표사진 조회가 대기 시간을 넘겼습니다. 가게 수={}", pending.size());
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		} catch (ExecutionException e) {
			log.warn("대표사진 조회에 실패했습니다. 원인={}", e.getCause().getClass().getSimpleName());
		}
	}

	private synchronized boolean acquire() {
		LocalDate today = LocalDate.now(KST);
		if (!today.equals(countDate)) {
			countDate = today;
			count = 0;
		}
		if (count >= properties.cardDailyLimit()) {
			return false;
		}
		count++;
		return true;
	}

	private synchronized void release() {
		count--;
	}
}
