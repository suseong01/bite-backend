package com.suseong01.bite.domain.store.service;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.store.dto.StoreSyncOutcome;
import com.suseong01.bite.domain.store.dto.StoreSyncResult;
import com.suseong01.bite.domain.store.dto.StoreSyncRow;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * 공공데이터 가게 행 목록을 {@code store}에 반영하고 건수를 센다. FUNC-STORE-001
 * 건 단위 실패 격리: 행마다 {@link StoreSyncRowService}의 별도 트랜잭션으로 처리하고, 한 건이 실패해도 나머지는 계속한다.
 * 그래서 이 메서드에는 트랜잭션을 걸지 않는다(걸면 모든 행이 한 트랜잭션에 묶인다).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StoreSyncService {

	private final StoreSyncRowService storeSyncRowService;

	/**
	 * FUNC-STORE-001 4~7단계를 행마다 실행한다.
	 *
	 * @param rows 공공데이터 행 목록
	 * @param syncedAt 이번 동기화 시각
	 * @return 처리·신규·수정·폐업·실패·건너뜀 건수
	 */
	public StoreSyncResult sync(List<StoreSyncRow> rows, LocalDateTime syncedAt) {
		int inserted = 0;
		int updated = 0;
		int closed = 0;
		int failed = 0;
		int skipped = 0;

		for (StoreSyncRow row : rows) {
			StoreSyncOutcome outcome = applySafely(row, syncedAt);
			switch (outcome) {
				case INSERTED -> inserted++;
				case UPDATED -> updated++;
				case CLOSED -> {
					updated++;
					closed++;
				}
				case SKIPPED -> skipped++;
				case FAILED -> failed++;
			}
		}

		return StoreSyncResult.builder()
			.processed(inserted + updated)
			.inserted(inserted)
			.updated(updated)
			.closed(closed)
			.failed(failed)
			.skipped(skipped)
			.build();
	}

	private StoreSyncOutcome applySafely(StoreSyncRow row, LocalDateTime syncedAt) {
		try {
			StoreSyncOutcome outcome = storeSyncRowService.apply(row, syncedAt);
			if (outcome == StoreSyncOutcome.FAILED) {
				log.warn("가게 동기화 실패(필수값 누락·지역 해석 불가) 관리번호={}", row.sourceKey());
			}
			return outcome;
		} catch (RuntimeException e) {
			// 그 행의 트랜잭션은 이미 롤백됐다. 실패 건으로 세고 다음 행으로 넘어간다
			log.warn("가게 동기화 실패 관리번호={}", row.sourceKey(), e);
			return StoreSyncOutcome.FAILED;
		}
	}
}
