package com.suseong01.bite.domain.store.service;

import static com.suseong01.bite.domain.store.StoreTestFixtures.*;
import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.suseong01.bite.domain.store.dto.StoreGeocodeStatus;
import com.suseong01.bite.domain.store.dto.StoreStatus;
import com.suseong01.bite.domain.store.dto.StoreSyncOutcome;
import com.suseong01.bite.domain.store.dto.StoreSyncRow;
import com.suseong01.bite.domain.store.dto.StoreSyncServiceType;

/**
 * FUNC-STORE-001 가게 데이터 동기화(행 하나 반영), FUNC-STORE-002 폐업 가게 처리의 수용 기준.
 * DB 대신 가짜 매퍼를 쓰고, 카테고리·지역·좌표·폐업 판단은 실제 서비스를 쓴다.
 */
class StoreSyncRowServiceTest {

	private static final LocalDateTime SYNCED_AT = LocalDateTime.of(2026, 12, 15, 2, 0);

	private final FakeStoreSyncMapper mapper = new FakeStoreSyncMapper();
	private final StoreSyncRowService service = new StoreSyncRowService(mapper, commonFacade(),
		new StoreGeocodeService(), new StoreClosureService(), new StoreSpecialtyDecider(commonFacade()));

	private StoreSyncOutcome apply(StoreSyncRow row) {
		return service.apply(row, SYNCED_AT);
	}

	@Test
	@DisplayName("AC-STORE-001-01: 새 관리번호는 INSERT 되고 카테고리·지역·좌표·카카오 매칭 대기가 지정된다")
	void insertsNewStore() {
		assertThat(apply(openRow("K1").build())).isEqualTo(StoreSyncOutcome.INSERTED);

		FakeStoreSyncMapper.Store store = mapper.get("K1");
		assertThat(store.name).isEqualTo("바이트 식당");
		assertThat(store.categoryId).isEqualTo(KOREAN_ID);
		assertThat(store.regionId).isEqualTo(GANGNAM_ID);
		assertThat(store.status).isEqualTo(StoreStatus.OPEN);
		assertThat(store.srcX).isEqualTo(SRC_X);
		assertThat(store.geocodeStatus).isEqualTo(StoreGeocodeStatus.OK);
		assertThat(store.lat).isNotNull();
		assertThat(store.kakaoMatchStatus).isEqualTo("PENDING");
		assertThat(store.syncedAt).isEqualTo(SYNCED_AT);
	}

	@Test
	@DisplayName("AC-STORE-001-01, 05: 있던 관리번호는 UPDATE 되고, 같은 행을 두 번 반영해도 가게가 하나다")
	void updatesExistingStoreWithoutDuplicate() {
		apply(openRow("K1").build());

		assertThat(apply(openRow("K1").name("바이트 식당 본점").build())).isEqualTo(StoreSyncOutcome.UPDATED);

		assertThat(mapper.stores).hasSize(1);
		assertThat(mapper.get("K1").name).isEqualTo("바이트 식당 본점");
	}

	@Test
	@DisplayName("좌표가 없으면 MISSING으로 저장한다(geocode_status를 항상 명시)")
	void missingCoordinates() {
		apply(openRow("K1").srcX(null).srcY(null).build());

		assertThat(mapper.get("K1").geocodeStatus).isEqualTo(StoreGeocodeStatus.MISSING);
		assertThat(mapper.get("K1").lat).isNull();
	}

	@Test
	@DisplayName("AC-STORE-001-06: 관리자가 고친 좌표는 유지하고 원본 좌표만 갱신한다")
	void keepsAdminFixedLocation() {
		FakeStoreSyncMapper.Store store = mapper.put("K1", GANGNAM_ADDRESS, StoreStatus.OPEN);
		store.lat = new BigDecimal("37.1234567");
		store.lng = new BigDecimal("127.1234567");
		store.geocodeStatus = StoreGeocodeStatus.OK;
		store.locationFixedAt = LocalDateTime.of(2026, 12, 1, 10, 0);

		apply(openRow("K1").srcX(null).srcY(null).build());

		assertThat(store.lat).isEqualByComparingTo("37.1234567");
		assertThat(store.lng).isEqualByComparingTo("127.1234567");
		assertThat(store.geocodeStatus).isEqualTo(StoreGeocodeStatus.OK);
		assertThat(store.srcX).isNull();
	}

	@Test
	@DisplayName("AC-STORE-001-07: 휴게음식점 커피숍은 카페로 동기화된다")
	void restCoffeeShopBecomesCafe() {
		StoreSyncRow row = openRow("K1").serviceType(StoreSyncServiceType.REST_RESTAURANT).uptaeName("커피숍").build();

		assertThat(apply(row)).isEqualTo(StoreSyncOutcome.INSERTED);
		assertThat(mapper.get("K1").categoryId).isEqualTo(CAFE_ID);
	}

	@Test
	@DisplayName("AC-STORE-001-07: 휴게음식점 편의점은 동기화하지 않고 실패로도 세지 않는다")
	void restConvenienceStoreIsSkipped() {
		StoreSyncRow row = openRow("K1").serviceType(StoreSyncServiceType.REST_RESTAURANT).uptaeName("편의점").build();

		assertThat(apply(row)).isEqualTo(StoreSyncOutcome.SKIPPED);
		assertThat(mapper.stores).isEmpty();
	}

	@Test
	@DisplayName("제과점영업은 업태와 관계없이 카페로 동기화된다")
	void bakeryBecomesCafe() {
		apply(openRow("K1").serviceType(StoreSyncServiceType.BAKERY).uptaeName("기타").build());

		assertThat(mapper.get("K1").categoryId).isEqualTo(CAFE_ID);
	}

	@Test
	@DisplayName("관리번호·사업장명이 없거나 지역을 찾지 못하면 실패 건이다")
	void missingRequiredOrRegionFails() {
		assertThat(apply(openRow(" ").build())).isEqualTo(StoreSyncOutcome.FAILED);
		assertThat(apply(openRow("K1").name(null).build())).isEqualTo(StoreSyncOutcome.FAILED);
		assertThat(apply(openRow("K2").roadAddress("어딘가 모르는 주소").build())).isEqualTo(StoreSyncOutcome.FAILED);
		assertThat(mapper.stores).isEmpty();
	}

	@Test
	@DisplayName("AC-STORE-002-01, 04: 있던 가게가 폐업 행으로 오면 CLOSED·폐업일이 기록되고 대기 중 폐업 신고가 ACCEPTED가 된다")
	void closesExistingStoreAndAcceptsReports() {
		FakeStoreSyncMapper.Store store = mapper.put("K1", GANGNAM_ADDRESS, StoreStatus.OPEN);
		mapper.addReport(store.id, "PENDING");
		LocalDate closedDate = LocalDate.of(2026, 12, 10);

		StoreSyncOutcome outcome = apply(openRow("K1").statusCode("03").closedDate(closedDate).build());

		assertThat(outcome).isEqualTo(StoreSyncOutcome.CLOSED);
		assertThat(store.status).isEqualTo(StoreStatus.CLOSED);
		assertThat(store.closedAt).isEqualTo(closedDate);
		assertThat(mapper.reports).singleElement().satisfies(r -> {
			assertThat(r.status()).isEqualTo("ACCEPTED");
			assertThat(r.handledAt()).isEqualTo(SYNCED_AT);
		});
	}

	@Test
	@DisplayName("폐업일자가 없으면 처리일을 폐업일로, 이미 폐업이면 기존 폐업일을 유지한다(멱등)")
	void closedDateFallbackAndIdempotent() {
		FakeStoreSyncMapper.Store store = mapper.put("K1", GANGNAM_ADDRESS, StoreStatus.OPEN);

		apply(openRow("K1").statusCode("03").build());
		assertThat(store.closedAt).isEqualTo(SYNCED_AT.toLocalDate());

		StoreSyncOutcome again = apply(openRow("K1").statusCode("03").closedDate(LocalDate.of(2027, 1, 1)).build());
		assertThat(again).isEqualTo(StoreSyncOutcome.UPDATED);
		assertThat(store.closedAt).isEqualTo(SYNCED_AT.toLocalDate());
	}

	@Test
	@DisplayName("store에 없는 폐업 가게는 INSERT 하지 않고 실패로도 세지 않는다")
	void newClosedStoreIsSkipped() {
		assertThat(apply(openRow("K1").statusCode("03").build())).isEqualTo(StoreSyncOutcome.SKIPPED);
		assertThat(mapper.stores).isEmpty();
	}

	@ParameterizedTest
	@ValueSource(strings = {"04", "05"})
	@DisplayName("영업상태코드 04(취소·말소)·05(제외·삭제)도 폐업으로 본다")
	void cancelledCodesClose(String code) {
		FakeStoreSyncMapper.Store store = mapper.put("K1", GANGNAM_ADDRESS, StoreStatus.OPEN);

		assertThat(apply(openRow("K1").statusCode(code).build())).isEqualTo(StoreSyncOutcome.CLOSED);
		assertThat(store.status).isEqualTo(StoreStatus.CLOSED);
	}

	@Test
	@DisplayName("AC-STORE-002-06: 영업상태코드 02(휴업) 신규 가게는 SUSPENDED로 들어간다")
	void suspendedCodeInsertsSuspended() {
		assertThat(apply(openRow("K1").statusCode("02").build())).isEqualTo(StoreSyncOutcome.INSERTED);
		assertThat(mapper.get("K1").status).isEqualTo(StoreStatus.SUSPENDED);
		assertThat(mapper.get("K1").closedAt).isNull();
	}

	@Test
	@DisplayName("AC-STORE-002-06: 영업 중이던 가게가 휴업(02)으로 오면 SUSPENDED가 되고 폐업일은 없다")
	void openBecomesSuspended() {
		FakeStoreSyncMapper.Store store = mapper.put("K1", GANGNAM_ADDRESS, StoreStatus.OPEN);

		assertThat(apply(openRow("K1").statusCode("02").build())).isEqualTo(StoreSyncOutcome.UPDATED);

		assertThat(store.status).isEqualTo(StoreStatus.SUSPENDED);
		assertThat(store.closedAt).isNull();
	}

	@Test
	@DisplayName("AC-STORE-002-05: 휴업 중이던 가게가 영업(01)으로 돌아오면 OPEN이 된다")
	void suspendedBecomesOpen() {
		FakeStoreSyncMapper.Store store = mapper.put("K1", GANGNAM_ADDRESS, StoreStatus.SUSPENDED);

		apply(openRow("K1").build());

		assertThat(store.status).isEqualTo(StoreStatus.OPEN);
	}

	@Test
	@DisplayName("AC-STORE-002-07: 휴업 중이던 가게가 폐업 행으로 오면 CLOSED·폐업일이 기록되고 대기 신고가 ACCEPTED가 된다")
	void suspendedBecomesClosed() {
		FakeStoreSyncMapper.Store store = mapper.put("K1", GANGNAM_ADDRESS, StoreStatus.SUSPENDED);
		mapper.addReport(store.id, "PENDING");
		LocalDate closedDate = LocalDate.of(2026, 12, 10);

		assertThat(apply(openRow("K1").statusCode("03").closedDate(closedDate).build()))
			.isEqualTo(StoreSyncOutcome.CLOSED);

		assertThat(store.status).isEqualTo(StoreStatus.CLOSED);
		assertThat(store.closedAt).isEqualTo(closedDate);
		assertThat(mapper.reports).singleElement().satisfies(r -> assertThat(r.status()).isEqualTo("ACCEPTED"));
	}

	@Test
	@DisplayName("관리자 폐업 우선: 폐업 신고가 ACCEPTED 된 가게는 공공데이터가 휴업(02)이어도 CLOSED를 유지한다")
	void adminClosureWinsOverSuspended() {
		FakeStoreSyncMapper.Store store = mapper.put("K1", GANGNAM_ADDRESS, StoreStatus.CLOSED);
		mapper.addReport(store.id, "ACCEPTED");

		apply(openRow("K1").statusCode("02").build());

		assertThat(store.status).isEqualTo(StoreStatus.CLOSED);
		assertThat(store.closedAt).isEqualTo(LocalDate.of(2026, 1, 1));
	}

	@Test
	@DisplayName("AC-STORE-002-05: 공공데이터로 폐업했던 가게가 영업으로 돌아오면 OPEN이 되고 폐업일이 지워진다")
	void reopensClosedStore() {
		FakeStoreSyncMapper.Store store = mapper.put("K1", GANGNAM_ADDRESS, StoreStatus.CLOSED);

		apply(openRow("K1").build());

		assertThat(store.status).isEqualTo(StoreStatus.OPEN);
		assertThat(store.closedAt).isNull();
	}

	@Test
	@DisplayName("관리자 폐업 우선: 폐업 신고가 ACCEPTED 된 가게는 공공데이터가 영업이어도 CLOSED를 유지한다")
	void adminClosureWins() {
		FakeStoreSyncMapper.Store store = mapper.put("K1", GANGNAM_ADDRESS, StoreStatus.CLOSED);
		mapper.addReport(store.id, "ACCEPTED");

		assertThat(apply(openRow("K1").name("새 이름").build())).isEqualTo(StoreSyncOutcome.UPDATED);

		assertThat(store.status).isEqualTo(StoreStatus.CLOSED);
		assertThat(store.closedAt).isEqualTo(LocalDate.of(2026, 1, 1));
		assertThat(store.name).isEqualTo("새 이름");
	}

	@Test
	@DisplayName("주소가 바뀐 가게만 카카오 매칭 대기로 바뀐다")
	void addressChangeMarksKakaoPending() {
		FakeStoreSyncMapper.Store store = mapper.put("K1", GANGNAM_ADDRESS, StoreStatus.OPEN);

		apply(openRow("K1").build());
		assertThat(store.kakaoMatchStatus).isEqualTo("MATCHED");

		apply(openRow("K1").roadAddress(MAPO_ADDRESS).build());
		assertThat(store.kakaoMatchStatus).isEqualTo("PENDING");
		assertThat(store.regionId).isEqualTo(MAPO_ID);
	}
}
