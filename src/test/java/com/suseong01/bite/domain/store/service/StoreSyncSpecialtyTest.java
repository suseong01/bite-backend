package com.suseong01.bite.domain.store.service;

import static com.suseong01.bite.domain.store.StoreTestFixtures.GANGNAM_ADDRESS;
import static com.suseong01.bite.domain.store.StoreTestFixtures.commonFacade;
import static com.suseong01.bite.domain.store.StoreTestFixtures.openRow;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.suseong01.bite.domain.common.CommonTestFixtures;
import com.suseong01.bite.domain.common.dto.CommonCategoryRow;
import com.suseong01.bite.domain.common.facade.CommonFacade;
import com.suseong01.bite.domain.store.dto.StoreStatus;
import com.suseong01.bite.domain.store.dto.StoreSyncRow;

/**
 * 가게 동기화의 특화 카테고리 1차 지정. FUNC-COMMON-002
 */
class StoreSyncSpecialtyTest {

	private static final int RAMEN = 21;
	private static final int DONKATSU = 22;
	private static final int BURGER = 23;

	private final FakeStoreSyncMapper mapper = new FakeStoreSyncMapper();
	private final CommonFacade facade = commonFacade(categories());
	private final StoreSyncRowService service = new StoreSyncRowService(mapper, facade,
		new StoreGeocodeService(), new StoreClosureService(), new StoreSpecialtyDecider(facade));

	private static List<CommonCategoryRow> categories() {
		List<CommonCategoryRow> rows = new ArrayList<>(CommonTestFixtures.baseCategories());
		rows.add(CommonTestFixtures.category(RAMEN, "라멘", "SPECIALTY", 3, 3));
		rows.add(CommonTestFixtures.category(DONKATSU, "돈카츠", "SPECIALTY", 3, 5));
		rows.add(CommonTestFixtures.category(BURGER, "수제버거", "SPECIALTY", 7, 7));
		return rows;
	}

	private Integer sync(StoreSyncRow row) {
		service.apply(row, LocalDateTime.of(2026, 12, 15, 2, 0));
		return mapper.get(row.sourceKey()).specialtyCategoryId;
	}

	@Test
	@DisplayName("AC-COMMON-002-01, 02: 신규 가게는 허용되는 특화만 지정하고 근거가 없으면 비워 둔다")
	void classifiesNewStore() {
		assertThat(sync(openRow("K1").name("홍대라멘").build())).isEqualTo(RAMEN);
		assertThat(sync(openRow("K2").name("왕돈까스").uptaeName("경양식").build())).isEqualTo(DONKATSU);
		assertThat(sync(openRow("K3").name("젤라멘토").build())).isNull();
		assertThat(sync(openRow("K4").name("바이트 식당").build())).isNull();
		// 중식에서는 라멘을 허용하지 않는다
		assertThat(sync(openRow("K5").name("홍대라멘").uptaeName("중국식").build())).isNull();
	}

	@Test
	@DisplayName("AC-COMMON-002-05: 허용되는 기존 값은 상호가 바뀌고 다시 동기화해도 유지한다")
	void keepsValidValue() {
		FakeStoreSyncMapper.Store store = mapper.put("K1", GANGNAM_ADDRESS, StoreStatus.OPEN);
		store.specialtyCategoryId = DONKATSU;

		assertThat(sync(openRow("K1").name("홍대라멘").build())).isEqualTo(DONKATSU);
		assertThat(sync(openRow("K1").name("바이트 식당").build())).isEqualTo(DONKATSU);
	}

	@Test
	@DisplayName("값이 비어 있으면 바뀐 상호로 분류한다")
	void classifiesRenamedStore() {
		assertThat(sync(openRow("K1").name("바이트 식당").build())).isNull();
		assertThat(sync(openRow("K1").name("바이트 라멘").build())).isEqualTo(RAMEN);
	}

	@Test
	@DisplayName("AC-COMMON-001-04: 업태가 바뀌어 조합이 무효가 되면 비우고 허용 후보로 다시 정한다")
	void reclassifiesWhenBaseChanges() {
		assertThat(sync(openRow("K1").name("라멘과 수제버거").uptaeName("일식").build())).isEqualTo(RAMEN);

		assertThat(sync(openRow("K1").name("라멘과 수제버거").uptaeName("패스트푸드").build())).isEqualTo(BURGER);
		assertThat(sync(openRow("K1").name("라멘과 수제버거").uptaeName("중국식").build())).isNull();
	}
}
