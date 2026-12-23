package com.suseong01.bite.domain.store.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;

import com.suseong01.bite.domain.store.dto.StoreListSortDirection;
import com.suseong01.bite.domain.store.dto.StoreWishInsertRow;
import com.suseong01.bite.domain.store.dto.StoreWishListRow;
import com.suseong01.bite.domain.store.dto.StoreWishPinRow;
import com.suseong01.bite.domain.store.dto.StoreWishRow;
import com.suseong01.bite.domain.store.dto.StoreWishSortField;

/**
 * wish 매퍼 SQL 확인. FUNC-MYP-001~004. 실행 중인 MySQL 이 필요하고 넣은 데이터는 롤백된다.
 */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class StoreWishMapperTest {

	@Autowired
	private StoreWishMapper wishMapper;

	@Autowired
	private JdbcTemplate jdbc;

	private int categoryId;
	private int otherCategoryId;
	private int regionId;
	private long me;
	private long other;
	private int seq;

	@BeforeEach
	void setUp() {
		categoryId = (int) insert("INSERT INTO category (name, kind) VALUES ('저장테스트분야', 'BASE')");
		otherCategoryId = (int) insert("INSERT INTO category (name, kind) VALUES ('저장테스트분야2', 'BASE')");
		regionId = (int) insert("INSERT INTO region (name, level) VALUES ('저장테스트시도', 'SIDO')");
		me = insert("INSERT INTO member (email, nickname) VALUES ('wish-me@test.local', '저장테스트나')");
		other = insert("INSERT INTO member (email, nickname) VALUES ('wish-other@test.local', '저장테스트남')");
	}

	/** 같은 트랜잭션(같은 커넥션)이라 LAST_INSERT_ID 로 생성 키를 읽는다 */
	private long insert(String sql, Object... args) {
		jdbc.update(sql, args);
		return jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
	}

	private long store(int category, Double lat) {
		return insert("INSERT INTO store (source_key, name, category_id, region_id, lat, lng, geocode_status, "
				+ "synced_at) VALUES (?, '저장테스트가게', ?, ?, ?, ?, ?, NOW())",
			"WISH-" + (++seq), category, regionId, lat, lat == null ? null : 127.0, lat == null ? "MISSING" : "OK");
	}

	private long wish(long member, long store, String createdAt) {
		return insert("INSERT INTO wish (member_id, store_id, reason, created_at) VALUES (?, ?, '메모', ?)",
			member, store, createdAt);
	}

	private void score(long store, String weightedScore) {
		jdbc.update("INSERT INTO store_score (store_id, review_count, weighted_score, calculated_at) "
			+ "VALUES (?, 1, ?, NOW())", store, weightedScore);
	}

	@Test
	@DisplayName("저장하면 id·시각이 생기고, 같은 가게를 다시 저장하면 UNIQUE 위반이다 (AC-MYP-001-01·02)")
	void insertAndDuplicate() {
		long storeId = store(categoryId, 37.5);
		StoreWishInsertRow row = new StoreWishInsertRow(me, storeId, "메모");
		wishMapper.insert(row);

		StoreWishRow saved = wishMapper.findByIdAndMember(row.getId(), me).orElseThrow();
		assertThat(saved.getStoreId()).isEqualTo(storeId);
		assertThat(saved.getReason()).isEqualTo("메모");
		assertThat(saved.getCreatedAt()).isNotNull();
		assertThatThrownBy(() -> wishMapper.insert(new StoreWishInsertRow(me, storeId, null)))
			.isInstanceOf(DuplicateKeyException.class);
	}

	@Test
	@DisplayName("남의 저장은 조회·수정·삭제되지 않는다 (AC-MYP-002-02)")
	void ownerOnly() {
		long wishId = wish(me, store(categoryId, 37.5), "2026-12-01 12:00:00");

		assertThat(wishMapper.findByIdAndMember(wishId, other)).isEmpty();
		assertThat(wishMapper.updateReason(wishId, other, "x")).isZero();
		assertThat(wishMapper.delete(wishId, other)).isZero();
		// 값이 같아도 조건에 맞으면 1
		assertThat(wishMapper.updateReason(wishId, me, "메모")).isEqualTo(1);
		assertThat(wishMapper.updateReason(wishId, me, null)).isEqualTo(1);
		assertThat(wishMapper.findByIdAndMember(wishId, me).orElseThrow().getReason()).isNull();
		assertThat(wishMapper.delete(wishId, me)).isEqualTo(1);
		assertThat(wishMapper.delete(wishId, me)).isZero();
	}

	@Test
	@DisplayName("목록은 본인 것만 저장 최신순이고 평점 정렬은 null 이 항상 맨 뒤다 (AC-MYP-003-01·03·04)")
	void page() {
		long low = store(categoryId, 37.5);
		long none = store(categoryId, 37.5);
		long high = store(otherCategoryId, 37.5);
		score(low, "3.000");
		score(high, "4.500");
		long wishLow = wish(me, low, "2026-12-01 12:00:00");
		long wishNone = wish(me, none, "2026-12-03 12:00:00");
		long wishHigh = wish(me, high, "2026-12-02 12:00:00");
		wish(other, low, "2026-12-04 12:00:00");

		assertThat(ids(null, StoreWishSortField.CREATED_AT, StoreListSortDirection.DESC))
			.containsExactly(wishNone, wishHigh, wishLow);
		assertThat(ids(null, StoreWishSortField.WEIGHTED_SCORE, StoreListSortDirection.DESC))
			.containsExactly(wishHigh, wishLow, wishNone);
		assertThat(ids(null, StoreWishSortField.WEIGHTED_SCORE, StoreListSortDirection.ASC))
			.containsExactly(wishLow, wishHigh, wishNone);
		assertThat(ids(categoryId, StoreWishSortField.CREATED_AT, StoreListSortDirection.ASC))
			.containsExactly(wishLow, wishNone);
		assertThat(wishMapper.count(me, null, null)).isEqualTo(3);
		assertThat(wishMapper.count(me, categoryId, null)).isEqualTo(2);
	}

	private java.util.List<Long> ids(Integer category, StoreWishSortField field, StoreListSortDirection direction) {
		return wishMapper.findPage(me, category, null, field, direction, 0, 20).stream()
			.map(StoreWishListRow::getWishId)
			.toList();
	}

	private long namedStore(String name, int category) {
		long storeId = store(category, 37.5);
		jdbc.update("UPDATE store SET name = ? WHERE id = ?", name, storeId);
		return storeId;
	}

	private java.util.List<Long> search(Integer category, String keyword) {
		return wishMapper.findPage(me, category, keyword, StoreWishSortField.CREATED_AT, StoreListSortDirection.DESC,
			0, 20).stream().map(StoreWishListRow::getWishId).toList();
	}

	@Test
	@DisplayName("keyword 는 본인 저장의 가게 이름 부분 일치이고 %·_ 를 글자 그대로 찾는다 (AC-MYP-003-07)")
	void keyword() {
		long ramen = namedStore("라멘집", categoryId);
		long wishRamen = wish(me, ramen, "2026-12-01 12:00:00");
		long wishPercent = wish(me, namedStore("100%순살", categoryId), "2026-12-02 12:00:00");
		long wishUnderscore = wish(me, namedStore("a_b식당", categoryId), "2026-12-03 12:00:00");
		long wishPlain = wish(me, namedStore("ab식당", otherCategoryId), "2026-12-04 12:00:00");
		wish(other, ramen, "2026-12-05 12:00:00");

		assertThat(search(null, "라멘")).containsExactly(wishRamen);
		assertThat(search(null, "%")).containsExactly(wishPercent);
		assertThat(search(null, "a_b")).containsExactly(wishUnderscore);
		assertThat(search(null, "식당")).containsExactly(wishPlain, wishUnderscore);
		assertThat(search(categoryId, "식당")).containsExactly(wishUnderscore);
		assertThat(search(null, "없는이름")).isEmpty();
		assertThat(wishMapper.count(me, null, "식당")).isEqualTo(2);
		assertThat(wishMapper.count(me, categoryId, "식당")).isEqualTo(1);
	}

	@Test
	@DisplayName("목록 행은 가게 좌표를 함께 읽고, 좌표 없는 가게는 null 이다 (AC-MYP-003-08)")
	void pageCoordinates() {
		wish(me, store(categoryId, 37.5), "2026-12-01 12:00:00");
		wish(me, store(categoryId, null), "2026-12-02 12:00:00");

		java.util.List<StoreWishListRow> rows = wishMapper.findPage(me, null, null, StoreWishSortField.CREATED_AT,
			StoreListSortDirection.DESC, 0, 20);

		assertThat(rows.get(0).getLat()).isNull();
		assertThat(rows.get(0).getLng()).isNull();
		assertThat(rows.get(1).getLat()).isEqualByComparingTo("37.5");
		assertThat(rows.get(1).getLng()).isEqualByComparingTo("127.0");
	}

	@Test
	@DisplayName("좌표 없는 가게는 핀에서 빠지고 따로 센다. 폐업 가게는 핀에 남는다 (AC-MYP-004-01~04)")
	void pins() {
		long closed = store(categoryId, 37.5);
		jdbc.update("UPDATE store SET status = 'CLOSED' WHERE id = ?", closed);
		long wishId = wish(me, closed, "2026-12-01 12:00:00");
		wish(me, store(categoryId, null), "2026-12-02 12:00:00");
		wish(other, store(categoryId, 37.5), "2026-12-02 12:00:00");

		assertThat(wishMapper.findPins(me, categoryId)).extracting(StoreWishPinRow::getWishId)
			.containsExactly(wishId);
		assertThat(wishMapper.findPins(me, null).get(0).getStatus().name()).isEqualTo("CLOSED");
		assertThat(wishMapper.countWithoutCoordinates(me, null)).isEqualTo(1);
		assertThat(wishMapper.countWithoutCoordinates(me, otherCategoryId)).isZero();
	}
}
