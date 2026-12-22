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

	@Test
	@DisplayName("reviewer_stat 행이 있으면 읽고 없으면 null 이다")
	void myStat() {
		long me = member("stat-me@test.local", "통계회원");
		long other = member("stat-other@test.local", "통계없는회원");
		jdbc.update("INSERT INTO reviewer_stat (member_id, review_count, avg_rating, rating_dist, calculated_at) "
			+ "VALUES (?, 1, 3.500, '{\"3.5-3.9\": 1}', '2026-12-10 04:00:00')", me);

		assertThat(statMapper.findMyStat(other)).isNull();
		assertThat(statMapper.findMyStat(me).getAvgRating()).isEqualByComparingTo("3.5");
		assertThat(statMapper.findMyStat(me).getRatingDist()).contains("3.5-3.9");
	}

	@Test
	@DisplayName("전체 평균은 숨김 리뷰와 탈퇴 회원의 리뷰를 뺀다")
	void averageRating() {
		long author = member("avg-a@test.local", "평균회원");
		long withdrawn = member("avg-b@test.local", "평균탈퇴회원");
		jdbc.update("UPDATE member SET status = 'WITHDRAWN' WHERE id = ?", withdrawn);
		jdbc.update("INSERT INTO category (name, kind) VALUES ('평균테스트분야', 'BASE')");
		long category = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
		jdbc.update("INSERT INTO region (name, level) VALUES ('평균테스트시도', 'SIDO')");
		long region = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
		jdbc.update("INSERT INTO store (source_key, name, category_id, region_id, synced_at) "
			+ "VALUES ('AVG-1', '평균테스트가게', ?, ?, NOW())", category, region);
		long store = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
		String insert = "INSERT INTO review (member_id, store_id, rating, content, location_verified_by, status) "
			+ "VALUES (?, ?, ?, '본문', 'GPS', ?)";
		jdbc.update(insert, author, store, "5.0", "HIDDEN");
		jdbc.update(insert, withdrawn, store, "1.0", "VISIBLE");

		java.math.BigDecimal expected = jdbc.queryForObject("SELECT AVG(r.rating) FROM review r "
			+ "JOIN member m ON m.id = r.member_id WHERE r.status = 'VISIBLE' AND m.status = 'ACTIVE'",
			java.math.BigDecimal.class);
		assertThat(statMapper.findAverageRating()).isEqualTo(expected);
	}
}
