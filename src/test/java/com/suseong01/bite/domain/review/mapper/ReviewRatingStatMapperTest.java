package com.suseong01.bite.domain.review.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * MY 평점 통계 SQL 확인. FUNC-MYP-011. 실행 중인 MySQL 이 필요하고 넣은 데이터는 롤백된다.
 */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class ReviewRatingStatMapperTest {

	@Autowired
	private ReviewRatingStatMapper statMapper;

	@Autowired
	private JdbcTemplate jdbc;

	private long member(String email, String nickname) {
		jdbc.update("INSERT INTO member (email, nickname) VALUES (?, ?)", email, nickname);
		return jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
	}

	private long insertStore(String key) {
		jdbc.update("INSERT INTO category (name, kind) VALUES ('평균테스트분야', 'BASE')");
		long category = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
		jdbc.update("INSERT INTO region (name, level) VALUES ('평균테스트시도', 'SIDO')");
		long region = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
		return insertStore(key, category, region);
	}

	private long insertStore(String key, long category, long region) {
		jdbc.update("INSERT INTO store (source_key, name, category_id, region_id, synced_at) "
			+ "VALUES (?, '평균테스트가게', ?, ?, NOW())", key, category, region);
		return jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
	}

	private void insertReview(long member, long store, String rating, String status) {
		jdbc.update("INSERT INTO review (member_id, store_id, rating, content, location_verified_by, status) "
			+ "VALUES (?, ?, ?, '본문', 'GPS', ?)", member, store, rating, status);
	}

	@Test
	@DisplayName("배치 결과 없이 내 공개 리뷰만 별점별로 센다. 숨김·남의 리뷰는 빼고, 없으면 빈 목록이다")
	void myRatingCounts() {
		long me = member("stat-me@test.local", "통계회원");
		long other = member("stat-other@test.local", "통계없는회원");
		long store1 = insertStore("STAT-1");
		long category = jdbc.queryForObject("SELECT category_id FROM store WHERE id = ?", Long.class, store1);
		long region = jdbc.queryForObject("SELECT region_id FROM store WHERE id = ?", Long.class, store1);
		long store2 = insertStore("STAT-2", category, region);
		long store3 = insertStore("STAT-3", category, region);
		insertReview(me, store1, "4.5", "VISIBLE");
		insertReview(me, store2, "4.5", "VISIBLE");
		insertReview(me, store3, "1.0", "HIDDEN");

		assertThat(statMapper.findMyRatingCounts(other)).isEmpty();
		assertThat(statMapper.findMyRatingCounts(me)).singleElement().satisfies(row -> {
			assertThat(row.getRating()).isEqualByComparingTo("4.5");
			assertThat(row.getReviewCount()).isEqualTo(2);
		});
	}

	@Test
	@DisplayName("전체 평균은 숨김 리뷰와 탈퇴 회원의 리뷰를 뺀다")
	void averageRating() {
		long author = member("avg-a@test.local", "평균회원");
		long withdrawn = member("avg-b@test.local", "평균탈퇴회원");
		jdbc.update("UPDATE member SET status = 'WITHDRAWN' WHERE id = ?", withdrawn);
		long store = insertStore("AVG-1");
		insertReview(author, store, "5.0", "HIDDEN");
		insertReview(withdrawn, store, "1.0", "VISIBLE");

		java.math.BigDecimal expected = jdbc.queryForObject("SELECT AVG(r.rating) FROM review r "
			+ "JOIN member m ON m.id = r.member_id WHERE r.status = 'VISIBLE' AND m.status = 'ACTIVE'",
			java.math.BigDecimal.class);
		assertThat(statMapper.findAverageRating()).isEqualTo(expected);
	}
}
