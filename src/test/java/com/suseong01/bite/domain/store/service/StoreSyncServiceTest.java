package com.suseong01.bite.domain.store.service;

import static com.suseong01.bite.domain.store.StoreTestFixtures.*;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.suseong01.bite.domain.store.dto.StoreStatus;
import com.suseong01.bite.domain.store.dto.StoreSyncResult;
import com.suseong01.bite.domain.store.dto.StoreSyncServiceType;
import com.suseong01.bite.domain.store.dto.StoreSyncWriteRow;

/**
 * FUNC-STORE-001 가게 데이터 동기화의 건 단위 실패 격리와 건수 집계.
 */
class StoreSyncServiceTest {

	private static final LocalDateTime SYNCED_AT = LocalDateTime.of(2026, 12, 15, 2, 0);

	private final FakeStoreSyncMapper mapper = new FakeStoreSyncMapper() {
		@Override
		public void insertStore(StoreSyncWriteRow row) {
			if (row.getSourceKey().equals("BOOM")) {
				throw new IllegalStateException("DB 오류 흉내");
			}
			super.insertStore(row);
		}
	};
	private final StoreSyncService service = new StoreSyncService(new StoreSyncRowService(mapper, commonFacade(),
		new StoreGeocodeService(), new StoreClosureService(), new StoreSpecialtyDecider(commonFacade())));

	@Test
	@DisplayName("AC-STORE-001-02: 한 건이 실패해도 나머지는 반영되고 건수가 집계된다")
	void isolatesFailuresAndCounts() {
		mapper.put("OLD", GANGNAM_ADDRESS, StoreStatus.OPEN);
		mapper.put("CLOSE", GANGNAM_ADDRESS, StoreStatus.OPEN);

		StoreSyncResult result = service.sync(List.of(
			openRow("NEW").build(),
			openRow("BOOM").build(),
			openRow("OLD").build(),
			openRow("CLOSE").statusCode("03").build(),
			openRow("GONE").statusCode("03").build(),
			openRow("CVS").serviceType(StoreSyncServiceType.REST_RESTAURANT).uptaeName("편의점").build(),
			openRow("NOWHERE").roadAddress("알 수 없는 주소").build()), SYNCED_AT);

		assertThat(result).isEqualTo(StoreSyncResult.builder()
			.processed(3).inserted(1).updated(2).closed(1).failed(2).skipped(2).build());
		assertThat(mapper.stores).containsOnlyKeys("OLD", "CLOSE", "NEW");
	}
}
