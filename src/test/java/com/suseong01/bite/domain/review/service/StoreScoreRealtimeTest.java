package com.suseong01.bite.domain.review.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import com.suseong01.bite.domain.review.dto.LocationVerifiedBy;
import com.suseong01.bite.domain.review.dto.ReviewInsertRow;
import com.suseong01.bite.domain.review.dto.ReviewUpdateInput;

/**
 * 리뷰를 쓰고 고치고 지울 때 store_score 가 실제로 바뀌는지 DB 로 확인한다. FUNC-RANKING-007 AC-RANKING-007-05·11·12
 * 실행 중인 MySQL 이 필요하고 넣은 데이터는 롤백된다.
 */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({ReviewCreateWriter.class, ReviewUpdateWriter.class, ReviewDeleteWriter.class, StoreScoreRefresher.class,
	StoreScoreRealtimeTest.Config.class})
class StoreScoreRealtimeTest {

	@TestConfiguration
	static class Config {

		@Bean
		ReviewScoreProperties testScoreProperties() {
			return ReviewScoreProperties.defaults();
		}
	}

	@Autowired
	private ReviewCreateWriter createWriter;

	@Autowired
	private ReviewUpdateWriter updateWriter;

	@Autowired
	private ReviewDeleteWriter deleteWriter;

	@Autowired
	private JdbcTemplate jdbc;

	private long storeId;
	private final List<Long> members = new ArrayList<>();

	@BeforeEach
	void setUp() {
		long category = insert("INSERT INTO category (name, kind) VALUES ('실시간테스트분야', 'BASE')");
		long region = insert("INSERT INTO region (name, level) VALUES ('실시간테스트시도', 'SIDO')");
		storeId = insert("INSERT INTO store (source_key, name, category_id, region_id, synced_at) "
			+ "VALUES ('REALTIME-1', '실시간테스트가게', ?, ?, NOW())", category, region);
		for (int i = 0; i < 5; i++) {
			members.add(insert("INSERT INTO member (email, nickname) VALUES (?, ?)", "rt-" + i + "@test.local",
				"실시간회원" + i));
		}
	}

	private long insert(String sql, Object... args) {
		jdbc.update(sql, args);
		return jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
	}

	private long write(int member, String rating) {
		return createWriter.write(ReviewInsertRow.builder().memberId(members.get(member)).storeId(storeId)
			.rating(new BigDecimal(rating)).content("본문").locationVerifiedBy(LocationVerifiedBy.GPS).build(),
			List.of(), List.of());
	}

	private void assertScore(String score, int count) {
		Map<String, Object> row = jdbc.queryForMap("SELECT * FROM store_score WHERE store_id = ?", storeId);
		assertThat((BigDecimal)row.get("weighted_score")).isEqualByComparingTo(score);
		assertThat(row.get("review_count")).isEqualTo(count);
	}

	@Test
	@DisplayName("작성·수정·삭제가 바로 단순 평균에 반영되고, 마지막 리뷰를 지우면 점수가 없어진다")
	void reflectsImmediately() {
		long first = write(0, "4.8");
		assertScore("4.8", 1);
		long second = write(1, "3.0");
		assertScore("3.9", 2);

		updateWriter.write(second, members.get(1), storeId,
			new ReviewUpdateInput(new BigDecimal("4.0"), "수정", List.of(), null, List.of()));
		assertScore("4.4", 2);

		deleteWriter.delete(first, members.get(0), storeId);
		assertScore("4.0", 1);
		deleteWriter.delete(second, members.get(1), storeId);
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM store_score WHERE store_id = ?", Integer.class, storeId))
			.isZero();
	}

	@Test
	@DisplayName("5건째부터는 배치에 맡기고, 지워서 4건이 되면 다시 단순 평균이다")
	void leavesFiveOrMoreToBatch() {
		for (int i = 0; i < 4; i++) {
			write(i, "4.0");
		}
		long fifth = write(4, "1.0");
		assertScore("4.0", 4);

		jdbc.update("UPDATE store_score SET weighted_score = 3.700, review_count = 5 WHERE store_id = ?", storeId);
		deleteWriter.delete(fifth, members.get(4), storeId);
		assertScore("4.0", 4);
	}
}
