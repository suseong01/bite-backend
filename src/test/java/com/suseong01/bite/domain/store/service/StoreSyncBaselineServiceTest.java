package com.suseong01.bite.domain.store.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.suseong01.bite.domain.store.dto.StoreStatus;
import com.suseong01.bite.domain.store.dto.StoreSyncWriteRow;

/**
 * 동기화 이력이 없을 때의 변경분 기준 시각. FUNC-STORE-001
 */
class StoreSyncBaselineServiceTest {

	private final FakeStoreSyncMapper mapper = new FakeStoreSyncMapper();
	private final StoreSyncBaselineService service = new StoreSyncBaselineService(mapper);

	@Test
	@DisplayName("가게가 하나도 없으면 null(전체 수신)이다")
	void emptyStore() {
		assertThat(service.findLastSourceModifiedAt()).isNull();
	}

	@Test
	@DisplayName("가게가 있으면 원본 갱신 시각 중 가장 늦은 값이다")
	void latestSourceModifiedAt() {
		LocalDateTime latest = LocalDateTime.of(2026, 12, 11, 18, 21, 53);
		mapper.insertStore(row("A-1", LocalDateTime.of(2020, 1, 1, 0, 0)));
		mapper.insertStore(row("A-2", latest));
		mapper.insertStore(row("A-3", LocalDateTime.of(2026, 1, 1, 0, 0)));

		assertThat(service.findLastSourceModifiedAt()).isEqualTo(latest);
	}

	private StoreSyncWriteRow row(String sourceKey, LocalDateTime sourceModifiedAt) {
		return StoreSyncWriteRow.builder().sourceKey(sourceKey).status(StoreStatus.OPEN)
			.sourceModifiedAt(sourceModifiedAt).build();
	}
}
