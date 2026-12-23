package com.suseong01.bite.domain.store.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

import com.suseong01.bite.domain.store.dto.StorePublicDataPage;
import com.suseong01.bite.domain.store.dto.StoreSyncResult;
import com.suseong01.bite.domain.store.dto.StoreSyncRow;
import com.suseong01.bite.domain.store.dto.StoreSyncServiceType;
import com.suseong01.bite.domain.store.facade.StoreFacade;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalErrorCode;

/**
 * FUNC-STORE-001 업종·페이지 반복 수신과 건수 합산, 도중 실패. 클라이언트와 반영은 가짜로 바꿔 검증한다.
 */
class StorePublicDataSyncServiceTest {

	private static final LocalDateTime LAST = LocalDateTime.of(2026, 12, 14, 2, 0);

	/** 요청한 (업종, 페이지, 마지막 성공 시각)을 기록하고 미리 정한 페이지를 돌려주는 가짜 클라이언트 */
	private static class FakeClient extends StorePublicDataClient {

		final Map<String, StorePublicDataPage> pages;
		final List<String> requests = new ArrayList<>();
		final List<LocalDateTime> sinceValues = new ArrayList<>();
		String failAt;

		FakeClient(Map<String, StorePublicDataPage> pages) {
			super(RestClient.create(), new StorePublicDataProperties("K", "u", "u", "u", 100, 3, Duration.ZERO));
			this.pages = pages;
		}

		@Override
		public StorePublicDataPage fetchPage(StoreSyncServiceType type, int pageNo, LocalDateTime lastSuccessAt) {
			String key = type + ":" + pageNo;
			requests.add(key);
			sinceValues.add(lastSuccessAt);
			if (key.equals(failAt)) {
				throw new BusinessException(GlobalErrorCode.EXTERNAL_API_ERROR);
			}
			return pages.getOrDefault(key, new StorePublicDataPage(List.of(), 0));
		}
	}

	/** 받은 행 목록을 모아 두고 행 수만큼 신규로 세는 가짜 반영 서비스 */
	private static class FakeSyncService extends StoreSyncService {

		final List<List<StoreSyncRow>> received = new ArrayList<>();
		final List<LocalDateTime> syncedAtValues = new ArrayList<>();

		FakeSyncService() {
			super(null);
		}

		@Override
		public StoreSyncResult sync(List<StoreSyncRow> rows, LocalDateTime syncedAt) {
			received.add(rows);
			syncedAtValues.add(syncedAt);
			return new StoreSyncResult(rows.size(), rows.size(), 0, 0, 0, 0);
		}
	}

	private static StorePublicDataPage page(int rowCount, int totalCount) {
		List<StoreSyncRow> rows = new ArrayList<>();
		for (int i = 0; i < rowCount; i++) {
			rows.add(StoreSyncRow.builder().sourceKey("K" + i).build());
		}
		return new StorePublicDataPage(rows, totalCount);
	}

	@Test
	@DisplayName("업종 3개를 모두 돌고, 전체 건수에 닿을 때까지 페이지를 이어서 받고, 건수를 합산한다")
	void loopsServiceTypesAndPages() {
		FakeClient client = new FakeClient(Map.of(
			"GENERAL_RESTAURANT:1", page(100, 250),
			"GENERAL_RESTAURANT:2", page(100, 250),
			"GENERAL_RESTAURANT:3", page(50, 250),
			"REST_RESTAURANT:1", page(10, 10)));
		FakeSyncService sync = new FakeSyncService();

		StoreSyncResult result = new StorePublicDataSyncService(client, sync).syncStores(LAST);

		assertThat(client.requests).containsExactly(
			"GENERAL_RESTAURANT:1", "GENERAL_RESTAURANT:2", "GENERAL_RESTAURANT:3",
			"REST_RESTAURANT:1", "BAKERY:1");
		assertThat(sync.received).extracting(List::size).containsExactly(100, 100, 50, 10);
		assertThat(result.processed()).isEqualTo(260);
		assertThat(result.inserted()).isEqualTo(260);
	}

	@Test
	@DisplayName("마지막 성공 시각은 모든 요청에 그대로 넘기고, 동기화 시각은 모든 페이지에 하나로 쓴다")
	void passesLastSuccessAtAndSingleSyncedAt() {
		FakeClient client = new FakeClient(Map.of("GENERAL_RESTAURANT:1", page(1, 1), "BAKERY:1", page(1, 1)));
		FakeSyncService sync = new FakeSyncService();

		new StorePublicDataSyncService(client, sync).syncStores(LAST);

		assertThat(client.sinceValues).containsOnly(LAST);
		assertThat(sync.syncedAtValues).hasSize(2).containsOnly(sync.syncedAtValues.get(0));
	}

	@Test
	@DisplayName("최초 적재는 마지막 성공 시각을 null로 넘긴다")
	void firstLoadPassesNull() {
		FakeClient client = new FakeClient(Map.of());

		new StorePublicDataSyncService(client, new FakeSyncService()).syncStores(null);

		assertThat(client.sinceValues).containsOnlyNulls();
	}

	@Test
	@DisplayName("중간에 API가 실패하면 예외로 알리고, 앞서 받은 페이지는 이미 반영돼 있다")
	void failureKeepsEarlierPages() {
		FakeClient client = new FakeClient(Map.of("GENERAL_RESTAURANT:1", page(100, 250)));
		client.failAt = "GENERAL_RESTAURANT:2";
		FakeSyncService sync = new FakeSyncService();

		assertThatThrownBy(() -> new StorePublicDataSyncService(client, sync).syncStores(LAST))
			.isInstanceOfSatisfying(BusinessException.class,
				e -> assertThat(e.getErrorCode()).isEqualTo(GlobalErrorCode.EXTERNAL_API_ERROR));

		assertThat(sync.received).hasSize(1);
		assertThat(client.requests).doesNotContain("REST_RESTAURANT:1");
	}

	@Test
	@DisplayName("StoreFacade.syncStores는 수신·반영 서비스 결과를 그대로 돌려준다")
	void facadeDelegates() {
		FakeClient client = new FakeClient(Map.of("GENERAL_RESTAURANT:1", page(3, 3)));
		StoreFacade facade = new StoreFacade(new StorePublicDataSyncService(client, new FakeSyncService()),
			new StoreSyncBaselineService(new FakeStoreSyncMapper()), new StoreQueryService(null), null, null, null, null);

		assertThat(facade.syncStores(LAST).processed()).isEqualTo(3);
		assertThat(facade.findLastSourceModifiedAt()).isNull();
	}

	@Test
	@DisplayName("건수 합산: 모든 항목이 더해진다")
	void resultPlus() {
		StoreSyncResult sum = new StoreSyncResult(5, 2, 3, 1, 4, 6).plus(new StoreSyncResult(1, 1, 0, 0, 1, 2));

		assertThat(sum).isEqualTo(new StoreSyncResult(6, 3, 3, 1, 5, 8));
		assertThat(StoreSyncResult.empty().plus(sum)).isEqualTo(sum);
	}
}
