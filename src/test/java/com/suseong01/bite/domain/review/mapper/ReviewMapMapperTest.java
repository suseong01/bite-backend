package com.suseong01.bite.domain.review.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;

import com.suseong01.bite.domain.review.dto.ReviewMapArea;
import com.suseong01.bite.domain.review.dto.ReviewMapFilter;
import com.suseong01.bite.domain.review.dto.ReviewMapPinRow;
import com.suseong01.bite.domain.review.dto.ReviewMapStoreRow;
import com.suseong01.bite.domain.review.dto.ReviewMapSummary;

/**
 * 내 리뷰 지도 SQL 확인. FUNC-MYP-006·008·010. 실행 중인 MySQL 이 필요하고 넣은 데이터는 롤백된다.
 */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class ReviewMapMapperTest {

	@Autowired
	private ReviewMapMapper mapMapper;

	@Autowired
	private JdbcTemplate jdbc;

	private long categoryId;
	private long otherCategoryId;
	private long seoulGu;
	private long sido;
	private long gu;
	private long me;
	private int seq;

	@BeforeEach
	void setUp() {
		categoryId = insert("INSERT INTO category (name, kind) VALUES ('지도테스트분야', 'BASE')");
		otherCategoryId = insert("INSERT INTO category (name, kind) VALUES ('지도테스트분야2', 'BASE')");
		long seoul = insert("INSERT INTO region (name, level) VALUES ('서울특별시', 'SIDO')");
		sido = insert("INSERT INTO region (name, level) VALUES ('지도테스트시도', 'SIDO')");
		seoulGu = insert("INSERT INTO region (name, level, parent_id) VALUES ('지도테스트구', 'SIGUNGU', ?)", seoul);
		gu = insert("INSERT INTO region (name, level, parent_id) VALUES ('지도테스트시군구', 'SIGUNGU', ?)", sido);
		me = member();
	}

	private long insert(String sql, Object... args) {
		jdbc.update(sql, args);
		return jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
	}

	private long member() {
		int n = ++seq;
		return insert("INSERT INTO member (email, nickname) VALUES (?, ?)", "map-" + n + "@test.local",
			"지도회원" + n);
	}

	private long store(long region, long category, Double lat) {
		return insert("INSERT INTO store (source_key, name, category_id, region_id, lat, lng, geocode_status, "
				+ "synced_at) VALUES (?, '지도테스트가게', ?, ?, ?, ?, ?, NOW())",
			"MAP-" + (++seq), category, region, lat, lat == null ? null : 127.0, lat == null ? "MISSING" : "OK");
	}

	private long review(long member, long store, String rating, String createdAt, String status) {
		return insert("INSERT INTO review (member_id, store_id, rating, content, location_verified_by, status, "
			+ "created_at) VALUES (?, ?, ?, '본문', 'GPS', ?, ?)", member, store, rating, status, createdAt);
	}

	private ReviewMapFilter all() {
		return new ReviewMapFilter(me, null, null, null);
	}

	@Test
	@DisplayName("본인의 공개 리뷰 중 좌표 있는 가게만 대상이고 서울은 구, 그 외는 시도로 묶인다")
	void targetAndGrouping() {
		long seoulStore = store(seoulGu, categoryId, 37.5);
		long otherStore = store(gu, categoryId, 35.1);
		review(me, seoulStore, "3.0", "2026-03-01 10:00:00", "VISIBLE");
		review(me, otherStore, "4.5", "2025-12-31 23:59:59", "VISIBLE");
		review(me, store(gu, categoryId, null), "5.0", "2026-03-01 10:00:00", "VISIBLE");
		review(me, store(gu, categoryId, 35.1), "1.0", "2026-03-01 10:00:00", "HIDDEN");
		review(member(), seoulStore, "1.0", "2026-03-01 10:00:00", "VISIBLE");

		List<ReviewMapStoreRow> rows = mapMapper.findStores(all());
		assertThat(rows).extracting(ReviewMapStoreRow::getStoreId).containsExactly(otherStore, seoulStore);
		assertThat(rows).extracting(row -> row.getRegionId().longValue()).containsExactly(sido, seoulGu);
		assertThat(rows).extracting(ReviewMapStoreRow::getRegionName)
			.containsExactly("지도테스트시도", "지도테스트구");

		ReviewMapSummary summary = mapMapper.summarize(all(), null);
		assertThat(summary.getReviewCount()).isEqualTo(2);
		assertThat(summary.getAvgRating()).isEqualByComparingTo("3.75");
		ReviewMapFilter year2026 = new ReviewMapFilter(me, LocalDateTime.of(2026, 1, 1, 0, 0),
			LocalDateTime.of(2027, 1, 1, 0, 0), null);
		assertThat(mapMapper.findStores(year2026)).extracting(ReviewMapStoreRow::getStoreId)
			.containsExactly(seoulStore);
		assertThat(mapMapper.summarize(all(), (int)sido).getReviewCount()).isEqualTo(1);
		ReviewMapSummary none = mapMapper.summarize(new ReviewMapFilter(me, null, null, (int)otherCategoryId), null);
		assertThat(none.getReviewCount()).isZero();
		assertThat(none.getAvgRating()).isNull();
	}

	@Test
	@DisplayName("핀은 지역(하위 포함) 또는 화면 영역으로 거르고 최신순이며 첫 사진을 붙인다")
	void pins() {
		long older = review(me, store(seoulGu, categoryId, 37.5), "3.0", "2026-03-01 10:00:00", "VISIBLE");
		long newer = review(me, store(gu, categoryId, 35.1), "4.0", "2026-03-02 10:00:00", "VISIBLE");
		for (int order = 2; order >= 1; order--) {
			jdbc.update("INSERT INTO review_photo (review_id, member_id, store_id, image_key, sort_order) "
				+ "SELECT id, member_id, store_id, ?, ? FROM review WHERE id = ?", "photo-" + order, order, newer);
		}

		ReviewMapArea korea = new ReviewMapArea(null, new BigDecimal("33"), new BigDecimal("124"),
			new BigDecimal("39"), new BigDecimal("132"));
		assertThat(mapMapper.findPins(all(), korea, 10)).extracting(ReviewMapPinRow::getReviewId)
			.containsExactly(newer, older);
		assertThat(mapMapper.findPins(all(), korea, 1)).hasSize(1);
		assertThat(mapMapper.findPins(all(), korea, 10).get(0).getImageKey()).isEqualTo("photo-1");

		ReviewMapArea inSido = new ReviewMapArea((int)sido, null, null, null, null);
		assertThat(mapMapper.findPins(all(), inSido, 10)).extracting(ReviewMapPinRow::getReviewId)
			.containsExactly(newer);
		ReviewMapArea south = new ReviewMapArea(null, new BigDecimal("33"), new BigDecimal("124"),
			new BigDecimal("36"), new BigDecimal("132"));
		assertThat(mapMapper.findPins(all(), south, 10)).extracting(ReviewMapPinRow::getReviewId)
			.containsExactly(newer);
	}
}
