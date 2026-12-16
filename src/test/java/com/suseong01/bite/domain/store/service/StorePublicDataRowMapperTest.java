package com.suseong01.bite.domain.store.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.LocalDateTime;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.suseong01.bite.domain.store.dto.StoreSyncRow;
import com.suseong01.bite.domain.store.dto.StoreSyncServiceType;

import tools.jackson.databind.json.JsonMapper;

/**
 * FUNC-STORE-001 공공데이터 응답 한 건 → 동기화 행 변환. 필드명은 추정값이다.
 */
class StorePublicDataRowMapperTest {

	private final JsonMapper jsonMapper = JsonMapper.builder().build();

	private StoreSyncRow map(String json) {
		return StorePublicDataRowMapper.toRow(StoreSyncServiceType.GENERAL_RESTAURANT, jsonMapper.readTree(json));
	}

	@Test
	@DisplayName("응답 한 건이 업종·관리번호·주소·좌표·최종수정시점을 담은 행으로 바뀐다")
	void mapsAllFields() {
		StoreSyncRow row = map("""
			{"MNG_NO":" K-1 ","BPLC_NM":"바이트 식당","SALS_STTS_CD":"01","CLSBIZ_YMD":"",
			 "ROAD_NM_ADDR":"서울특별시 강남구 테헤란로 1","LOTNO_ADDR":"서울특별시 강남구 역삼동 1",
			 "TELNO":"02-123-4567","BZSTAT_SE_NM":"한식","CRD_INFO_X":"202000.5","CRD_INFO_Y":"444000.25",
			 "DAT_UPDT_PNT":"20261214093015"}
			""");

		assertThat(row.serviceType()).isEqualTo(StoreSyncServiceType.GENERAL_RESTAURANT);
		assertThat(row.sourceKey()).isEqualTo("K-1");
		assertThat(row.name()).isEqualTo("바이트 식당");
		assertThat(row.statusCode()).isEqualTo("01");
		assertThat(row.closedDate()).isNull();
		assertThat(row.uptaeName()).isEqualTo("한식");
		assertThat(row.srcX()).isEqualTo(202000.5);
		assertThat(row.srcY()).isEqualTo(444000.25);
		assertThat(row.sourceModifiedAt()).isEqualTo(LocalDateTime.of(2026, 12, 14, 9, 30, 15));
	}

	@Test
	@DisplayName("폐업일자는 구분자가 있어도 읽고, 없거나 깨진 값은 null로 둔다")
	void parsesClosedDate() {
		assertThat(map("{\"CLSBIZ_YMD\":\"2026-12-10\"}").closedDate()).isEqualTo(LocalDate.of(2026, 12, 10));
		assertThat(map("{\"CLSBIZ_YMD\":\"20261210\"}").closedDate()).isEqualTo(LocalDate.of(2026, 12, 10));
		assertThat(map("{\"CLSBIZ_YMD\":\"abc\"}").closedDate()).isNull();
		assertThat(map("{\"CLSBIZ_YMD\":\"20261340\"}").closedDate()).isNull();
	}

	@Test
	@DisplayName("값이 없거나 숫자가 아니면 예외 없이 null로 두고 필수값 검사는 동기화에 맡긴다")
	void emptyValuesBecomeNull() {
		StoreSyncRow row = map("{\"MNG_NO\":null,\"CRD_INFO_X\":\"\",\"CRD_INFO_Y\":\"x\"}");

		assertThat(row.sourceKey()).isNull();
		assertThat(row.name()).isNull();
		assertThat(row.srcX()).isNull();
		assertThat(row.srcY()).isNull();
		assertThat(row.sourceModifiedAt()).isNull();
	}

	@Test
	@DisplayName("최종수정시점이 날짜만 있으면 그 날 0시로 읽는다")
	void modifiedAtDateOnly() {
		assertThat(map("{\"DAT_UPDT_PNT\":\"2026-12-14\"}").sourceModifiedAt())
			.isEqualTo(LocalDateTime.of(2026, 12, 14, 0, 0));
	}
}
