package com.suseong01.bite.domain.store.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;

import com.suseong01.bite.domain.store.dto.StoreMapCondition;
import com.suseong01.bite.domain.store.dto.StoreMapRow;
import com.suseong01.bite.domain.store.dto.StoreNearbyCondition;
import com.suseong01.bite.domain.store.dto.StoreNearbyRow;

/**
 * 지도 범위·내 주변 매퍼 SQL 확인. FUNC-STORE-006, FUNC-STORE-007, AC-STORE-006-01·02·04, AC-STORE-007-01
 * 실행 중인 MySQL이 필요하다. MyBatis 계층만 띄우며(@MybatisTest), 테스트에서 넣은 데이터는 롤백된다.
 * 개발 DB의 실제 가게와 섞이지 않도록 가게가 없는 좌표(위도 10, 경도 10 부근)를 쓴다.
 */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class StoreMapMapperTest {

	/** 개발 DB의 실제 랭킹일보다 항상 나중이라 이 테스트의 랭킹이 "최신"이 된다 */
	private static final LocalDate LATEST_RANKING_DATE = LocalDate.of(2099, 1, 1);
	private static final double LAT = 10.0;
	private static final double LNG = 10.0;
	/** 위도 1m 에 해당하는 도 */
	private static final double DEGREES_PER_METER = 1 / 111_195.0;

	@Autowired
	private StoreMapMapper mapper;

	@Autowired
	private JdbcTemplate jdbc;

	private int categoryId;
	private int otherCategoryId;
	private int regionId;
	private int seq;

	@BeforeEach
	void setUp() {
		categoryId = (int) insertAndGetId("INSERT INTO category (name, kind) VALUES ('지도테스트분야', 'BASE')");
		otherCategoryId = (int) insertAndGetId("INSERT INTO category (name, kind) VALUES ('지도테스트분야2', 'BASE')");
		regionId = (int) insertAndGetId("INSERT INTO region (name, level) VALUES ('지도테스트시도', 'SIDO')");
	}

	// ---------- 헬퍼 ----------

	private long insertAndGetId(String sql, Object... args) {
		GeneratedKeyHolder keyHolder = new GeneratedKeyHolder();
		jdbc.update(con -> {
			var ps = con.prepareStatement(sql, new String[] {"id"});
			for (int i = 0; i < args.length; i++) {
				ps.setObject(i + 1, args[i]);
			}
			return ps;
		}, keyHolder);
		return keyHolder.getKey().longValue();
	}

	/** 기준 좌표에서 북쪽으로 meters 떨어진 가게 */
	private long store(double meters, int category, String status, String geocodeStatus) {
		return insertAndGetId("INSERT INTO store (source_key, name, category_id, region_id, status, lat, lng, "
				+ "geocode_status, synced_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, NOW())",
			"map-test-" + (++seq), "지도가게" + seq, category, regionId, status, LAT + meters * DEGREES_PER_METER, LNG,
			geocodeStatus);
	}

	private long openStore(double meters) {
		return store(meters, categoryId, "OPEN", "OK");
	}

	private void score(long storeId, String weightedScore) {
		jdbc.update("INSERT INTO store_score (store_id, weighted_score, review_count, calculated_at) "
			+ "VALUES (?, ?, 10, NOW())", storeId, new BigDecimal(weightedScore));
	}

	private void ranking(long storeId, String type, LocalDate date, int rankNo) {
		jdbc.update("INSERT INTO ranking (ranking_type, ranking_date, region_id, category_id, rank_no, store_id) "
			+ "VALUES (?, ?, ?, 0, ?, ?)", type, date, regionId, rankNo, storeId);
	}

	private StoreMapCondition bounds(Integer category, int limit) {
		return new StoreMapCondition(new BigDecimal("9.9000000"), new BigDecimal("9.9000000"),
			new BigDecimal("10.1000000"), new BigDecimal("10.1000000"), category, limit);
	}

	private StoreNearbyCondition around(int radius, Integer category, int page, int size) {
		return new StoreNearbyCondition(BigDecimal.valueOf(LAT), BigDecimal.valueOf(LNG), radius, category, page,
			size);
	}

	private List<Long> inBounds(Integer category, int limit) {
		return mapper.findInBounds(bounds(category, limit)).stream().map(StoreMapRow::getStoreId).toList();
	}

	private List<Long> nearby(StoreNearbyCondition condition) {
		return mapper.findNearby(condition).stream().map(StoreNearbyRow::getStoreId).toList();
	}

	// ---------- 지도 범위 ----------

	@Test
	@DisplayName("범위 안의 영업·휴업이면서 좌표가 있는 가게만 나온다")
	void mapFilters() {
		long open = openStore(0);
		long suspended = store(10, categoryId, "SUSPENDED", "OK");
		store(20, categoryId, "CLOSED", "OK");
		store(30, categoryId, "OPEN", "FAILED");
		openStore(50_000); // 사각형 밖(위도 10.45)

		assertThat(inBounds(null, 10)).containsExactlyInAnyOrder(open, suspended);
	}

	@Test
	@DisplayName("평점 높은 순(null 은 뒤), 같으면 ID 내림차순으로 limit + 1 개까지 읽는다")
	void mapOrderAndLimit() {
		long noScore = openStore(0);
		long low = openStore(10);
		long high = openStore(20);
		long highLater = openStore(30);
		score(low, "3.100");
		score(high, "4.500");
		score(highLater, "4.500");

		assertThat(inBounds(null, 10)).containsExactly(highLater, high, low, noScore);
		assertThat(inBounds(null, 2)).containsExactly(highLater, high, low);
	}

	@Test
	@DisplayName("카테고리로 거르고 마커 값을 매핑한다")
	void mapCategoryAndColumns() {
		openStore(0);
		long target = store(10, otherCategoryId, "OPEN", "OK");
		score(target, "4.312");

		List<StoreMapRow> rows = mapper.findInBounds(bounds(otherCategoryId, 10));

		assertThat(rows).singleElement().satisfies(row -> {
			assertThat(row.getStoreId()).isEqualTo(target);
			assertThat(row.getCategoryId()).isEqualTo(otherCategoryId);
			assertThat(row.getWeightedScore()).isEqualByComparingTo("4.312");
			assertThat(row.getLat().scale()).isEqualTo(7);
			assertThat(row.getLng()).isEqualByComparingTo("10");
		});
	}

	@Test
	@DisplayName("최신 REALTIME 랭킹에 든 가게만 rankBadge 가 true")
	void mapRankBadge() {
		long latest = openStore(0);
		long past = openStore(10);
		long trend = openStore(20);
		ranking(latest, "REALTIME", LATEST_RANKING_DATE, 100);
		ranking(past, "REALTIME", LATEST_RANKING_DATE.minusDays(1), 1);
		ranking(trend, "TREND", LATEST_RANKING_DATE, 1);

		assertThat(mapper.findInBounds(bounds(null, 10)))
			.filteredOn(StoreMapRow::isRankBadge)
			.extracting(StoreMapRow::getStoreId)
			.containsExactly(latest);
	}

	// ---------- 내 주변 ----------

	@Test
	@DisplayName("반경 안의 영업·휴업 가게만 가까운 순으로 거리와 함께 나온다")
	void nearbyRadius() {
		long far = openStore(900);
		long near = openStore(100);
		long suspended = store(300, categoryId, "SUSPENDED", "OK");
		openStore(1_005); // 사각형 안이지만 반경 밖
		store(50, categoryId, "CLOSED", "OK");
		store(60, categoryId, "OPEN", "MISSING");

		List<StoreNearbyRow> rows = mapper.findNearby(around(1000, null, 0, 20));

		assertThat(rows).extracting(StoreNearbyRow::getStoreId).containsExactly(near, suspended, far);
		assertThat(rows).extracting(StoreNearbyRow::getDistanceM).containsExactly(100, 300, 900);
		assertThat(mapper.countNearby(around(1000, null, 0, 20))).isEqualTo(3);
	}

	@Test
	@DisplayName("거리가 같으면 ID 내림차순이고 페이지를 나눠 읽는다")
	void nearbyTieAndPaging() {
		long first = openStore(100);
		long second = openStore(100);
		long third = openStore(200);

		assertThat(nearby(around(500, null, 0, 2))).containsExactly(second, first);
		assertThat(nearby(around(500, null, 1, 2))).containsExactly(third);
		assertThat(mapper.countNearby(around(500, null, 1, 2))).isEqualTo(3);
	}

	@Test
	@DisplayName("카테고리로 거른다")
	void nearbyCategory() {
		openStore(10);
		long target = store(20, otherCategoryId, "OPEN", "OK");

		assertThat(nearby(around(500, otherCategoryId, 0, 20))).containsExactly(target);
		assertThat(mapper.countNearby(around(500, otherCategoryId, 0, 20))).isEqualTo(1);
	}
}
