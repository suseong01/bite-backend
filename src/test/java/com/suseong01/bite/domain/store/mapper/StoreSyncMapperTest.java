package com.suseong01.bite.domain.store.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;

import com.suseong01.bite.domain.store.dto.StoreGeocodeStatus;
import com.suseong01.bite.domain.store.dto.StoreStatus;
import com.suseong01.bite.domain.store.dto.StoreSyncCurrentRow;
import com.suseong01.bite.domain.store.dto.StoreSyncWriteRow;

/**
 * 가게 동기화 매퍼 SQL 확인. FUNC-STORE-001, FUNC-STORE-002
 * 실행 중인 MySQL이 필요하다. MyBatis 계층만 띄우며(@MybatisTest), 테스트에서 넣은 카테고리·지역·회원·가게는 롤백된다.
 */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class StoreSyncMapperTest {

	private static final String SOURCE_KEY = "TEST-SYNC-0001";
	private static final LocalDateTime SYNCED_AT = LocalDateTime.of(2026, 12, 15, 2, 0);

	@Autowired
	private StoreSyncMapper mapper;

	@Autowired
	private JdbcTemplate jdbc;

	private int categoryId;
	private int regionId;

	@BeforeEach
	void setUp() {
		categoryId = insertAndGetId("INSERT INTO category (name, kind) VALUES ('동기화테스트카테고리', 'BASE')");
		regionId = insertAndGetId("INSERT INTO region (name, level) VALUES ('동기화테스트지역', 'SIGUNGU')");
	}

	private int insertAndGetId(String sql) {
		GeneratedKeyHolder keyHolder = new GeneratedKeyHolder();
		jdbc.update(con -> con.prepareStatement(sql, new String[] {"id"}), keyHolder);
		return keyHolder.getKey().intValue();
	}

	private StoreSyncWriteRow.StoreSyncWriteRowBuilder write() {
		return StoreSyncWriteRow.builder()
			.sourceKey(SOURCE_KEY)
			.name("바이트 식당")
			.categoryId(categoryId)
			.regionId(regionId)
			.roadAddress("서울특별시 강남구 테헤란로 1")
			.status(StoreStatus.OPEN)
			.srcX(202000.0)
			.srcY(444000.0)
			.lat(new BigDecimal("37.4900000"))
			.lng(new BigDecimal("127.0200000"))
			.geocodeStatus(StoreGeocodeStatus.OK)
			.updateLocation(true)
			.syncedAt(SYNCED_AT);
	}

	private Map<String, Object> storeRow() {
		return jdbc.queryForMap("SELECT * FROM store WHERE source_key = ?", SOURCE_KEY);
	}

	@Test
	@DisplayName("특화 카테고리를 넣고 읽으며, updateSpecialty 가 아니면 덮어쓰지 않는다. FUNC-COMMON-002")
	void specialtyColumn() {
		int specialtyId = insertAndGetId(
			"INSERT INTO category (name, kind, parent_id) VALUES ('동기화테스트특화', 'SPECIALTY', " + categoryId + ")");
		mapper.insertStore(write().specialtyCategoryId(specialtyId).build());
		StoreSyncCurrentRow found = mapper.findBySourceKey(SOURCE_KEY).orElseThrow();
		assertThat(found.getSpecialtyCategoryId()).isEqualTo(specialtyId);

		mapper.updateStore(write().id(found.getId()).build());
		assertThat(storeRow().get("specialty_category_id")).isEqualTo(specialtyId);

		mapper.updateStore(write().id(found.getId()).updateSpecialty(true).build());
		assertThat(storeRow().get("specialty_category_id")).isNull();
	}

	@Test
	@DisplayName("새 가게를 넣으면 관리번호로 찾을 수 있고 카카오 매칭 대기·좌표 상태가 저장된다")
	void insertAndFind() {
		mapper.insertStore(write().geocodeStatus(StoreGeocodeStatus.MISSING).lat(null).lng(null).build());

		StoreSyncCurrentRow found = mapper.findBySourceKey(SOURCE_KEY).orElseThrow();
		assertThat(found.getStatus()).isEqualTo(StoreStatus.OPEN);
		assertThat(found.getRoadAddress()).isEqualTo("서울특별시 강남구 테헤란로 1");
		assertThat(found.getLocationFixedAt()).isNull();

		Map<String, Object> row = storeRow();
		assertThat(row.get("geocode_status")).isEqualTo("MISSING");
		assertThat(row.get("kakao_match_status")).isEqualTo("PENDING");
		assertThat(mapper.findBySourceKey("NO-SUCH-KEY")).isEmpty();
	}

	@Test
	@DisplayName("원본 갱신 시각의 최댓값을 찾는다(실제 적재된 가게가 있어도 더 늦은 값이 최댓값이다)")
	void findsLastSourceModifiedAt() {
		LocalDateTime latest = LocalDateTime.of(2099, 1, 1, 0, 0);
		mapper.insertStore(write().sourceModifiedAt(latest).build());

		assertThat(mapper.findLastSourceModifiedAt()).isEqualTo(latest);
	}

	@Test
	@DisplayName("휴업(SUSPENDED) 상태로 저장하고 다시 읽을 수 있다")
	void savesSuspendedStatus() {
		mapper.insertStore(write().status(StoreStatus.SUSPENDED).build());

		assertThat(mapper.findBySourceKey(SOURCE_KEY).orElseThrow().getStatus()).isEqualTo(StoreStatus.SUSPENDED);
		assertThat(storeRow().get("status")).isEqualTo("SUSPENDED");
	}

	@Test
	@DisplayName("updateLocation이 false면 lat·lng·geocode_status는 그대로고 원본 좌표·상태·폐업일은 바뀐다")
	void updateKeepsFixedLocation() {
		mapper.insertStore(write().build());
		jdbc.update("UPDATE store SET kakao_match_status = 'MATCHED' WHERE source_key = ?", SOURCE_KEY);
		Long id = mapper.findBySourceKey(SOURCE_KEY).orElseThrow().getId();

		int changed = mapper.updateStore(write().id(id)
			.status(StoreStatus.CLOSED).closedAt(LocalDate.of(2026, 12, 10))
			.srcX(null).srcY(null).lat(null).lng(null).geocodeStatus(StoreGeocodeStatus.MISSING)
			.updateLocation(false).kakaoMatchPending(false)
			.build());

		assertThat(changed).isEqualTo(1);
		Map<String, Object> row = storeRow();
		assertThat((BigDecimal)row.get("lat")).isEqualByComparingTo("37.49");
		assertThat(row.get("geocode_status")).isEqualTo("OK");
		assertThat(row.get("src_x")).isNull();
		assertThat(row.get("status")).isEqualTo("CLOSED");
		assertThat(row.get("closed_at").toString()).isEqualTo("2026-12-10");
		assertThat(row.get("kakao_match_status")).isEqualTo("MATCHED");
	}

	@Test
	@DisplayName("대기 중 폐업 신고만 ACCEPTED로 닫히고, 신고 상태별 존재 여부를 확인할 수 있다")
	void closureReports() {
		mapper.insertStore(write().build());
		Long storeId = mapper.findBySourceKey(SOURCE_KEY).orElseThrow().getId();
		long memberId = insertAndGetId("INSERT INTO member (email, nickname) "
			+ "VALUES ('sync-test@example.com', '동기화테스트회원')");
		jdbc.update("INSERT INTO store_report (store_id, member_id, report_type, status) "
			+ "VALUES (?, ?, 'CLOSED', 'PENDING')", storeId, memberId);
		jdbc.update("INSERT INTO store_report (store_id, member_id, report_type, status) "
			+ "VALUES (?, ?, 'INFO_EDIT', 'PENDING')", storeId, memberId);

		assertThat(mapper.existsClosureReport(storeId, "PENDING")).isTrue();
		assertThat(mapper.existsClosureReport(storeId, "ACCEPTED")).isFalse();

		assertThat(mapper.acceptPendingClosureReports(storeId, SYNCED_AT)).isEqualTo(1);

		assertThat(mapper.existsClosureReport(storeId, "ACCEPTED")).isTrue();
		String infoEditStatus = jdbc.queryForObject(
			"SELECT status FROM store_report WHERE store_id = ? AND report_type = 'INFO_EDIT'", String.class, storeId);
		assertThat(infoEditStatus).isEqualTo("PENDING");
	}
}
