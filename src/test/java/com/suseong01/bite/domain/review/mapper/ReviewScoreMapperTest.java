package com.suseong01.bite.domain.review.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;

import com.suseong01.bite.domain.review.dto.ReviewFollowerCountRow;
import com.suseong01.bite.domain.review.dto.ReviewScoreInputRow;
import com.suseong01.bite.domain.review.dto.ReviewStoreScoreAggregateRow;
import com.suseong01.bite.domain.review.dto.ReviewStoreScoreUpsertRow;
import com.suseong01.bite.domain.review.dto.ReviewWeightUpsertRow;
import com.suseong01.bite.domain.review.dto.ReviewerExpertiseUpsertRow;
import com.suseong01.bite.domain.review.dto.ReviewerStatUpsertRow;

/**
 * 별점 가중치 배치 매퍼 SQL 확인. FUNC-RANKING-006, FUNC-RANKING-007
 * 실행 중인 MySQL이 필요하다. MyBatis 계층만 띄우며(@MybatisTest), 테스트에서 넣은 데이터는 롤백된다.
 * 이미 들어 있는 데이터가 섞여 있을 수 있어 이 테스트가 만든 회원·가게·리뷰만 골라 확인한다.
 */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class ReviewScoreMapperTest {

	private static final LocalDateTime OLD = LocalDateTime.of(2020, 1, 1, 0, 0);

	@Autowired
	private ReviewScoreMapper mapper;

	@Autowired
	private JdbcTemplate jdbc;

	private int categoryId;
	private long author;
	private long activeFollower;
	private long noReviewFollower;
	private long withdrawnFollower;
	private long hiddenOnlyFollower;
	private long store1;
	private long store2;

	@BeforeEach
	void setUp() {
		categoryId = (int)insert("INSERT INTO category (name, kind) VALUES ('점수매퍼테스트분야', 'BASE')");
		int regionId = (int)insert("INSERT INTO region (name, level) VALUES ('점수매퍼테스트지역', 'SIGUNGU')");
		author = member("sm-author@test.local", "점수작성자", "ACTIVE");
		activeFollower = member("sm-f1@test.local", "점수팔로워1", "ACTIVE");
		noReviewFollower = member("sm-f2@test.local", "점수팔로워2", "ACTIVE");
		withdrawnFollower = member("sm-f3@test.local", "점수팔로워3", "WITHDRAWN");
		hiddenOnlyFollower = member("sm-f4@test.local", "점수팔로워4", "ACTIVE");
		store1 = store("SM-STORE-1", "점수가게1", regionId);
		store2 = store("SM-STORE-2", "점수가게2", regionId);
	}

	private long insert(String sql) {
		GeneratedKeyHolder keyHolder = new GeneratedKeyHolder();
		jdbc.update(con -> con.prepareStatement(sql, new String[] {"id"}), keyHolder);
		return keyHolder.getKey().longValue();
	}

	private long member(String email, String nickname, String status) {
		return insert("INSERT INTO member (email, nickname, status) VALUES ('" + email + "', '" + nickname + "', '"
			+ status + "')");
	}

	private long store(String sourceKey, String name, int regionId) {
		return insert("INSERT INTO store (source_key, name, category_id, region_id, synced_at) VALUES ('" + sourceKey
			+ "', '" + name + "', " + categoryId + ", " + regionId + ", NOW())");
	}

	private long review(long member, long store, String rating, String status) {
		return insert("INSERT INTO review (member_id, store_id, rating, content, location_verified_by, status) VALUES ("
			+ member + ", " + store + ", " + rating + ", '맛있다', 'GPS', '" + status + "')");
	}

	private void follow(long follower, long following) {
		jdbc.update("INSERT INTO member_follow (follower_id, following_id) VALUES (?, ?)", follower, following);
	}

	private void weight(long reviewId, String adjusted, String weight) {
		mapper.upsertReviewWeights(List.of(new ReviewWeightUpsertRow(reviewId, new BigDecimal(adjusted),
			new BigDecimal(weight), BigDecimal.ONE)), LocalDateTime.now());
	}

	@Test
	@DisplayName("AC-006-04: 반영 리뷰만 읽는다. 숨김 리뷰와 탈퇴 회원 리뷰는 빠지고 가게의 기본 카테고리가 따라온다")
	void findCountedReviews() {
		long visible = review(author, store1, "4.5", "VISIBLE");
		long hidden = review(author, store2, "3.0", "HIDDEN");
		long withdrawn = review(withdrawnFollower, store1, "2.0", "VISIBLE");

		List<ReviewScoreInputRow> rows = mapper.findCountedReviews();

		List<Long> ids = rows.stream().map(ReviewScoreInputRow::getReviewId).toList();
		assertThat(ids).contains(visible).doesNotContain(hidden, withdrawn);
		ReviewScoreInputRow row = rows.stream().filter(r -> r.getReviewId() == visible).findFirst().orElseThrow();
		assertThat(row.getMemberId()).isEqualTo(author);
		assertThat(row.getStoreId()).isEqualTo(store1);
		assertThat(row.getCategoryId()).isEqualTo(categoryId);
		assertThat(row.getRating()).isEqualTo(4.5);
		assertThat(row.getCreatedAt()).isNotNull();
	}

	@Test
	@DisplayName("AC-006-04·09: 팔로워 수는 ACTIVE 이고 반영 리뷰를 쓴 팔로워만 센다")
	void findFollowerCounts() {
		review(activeFollower, store1, "4.0", "VISIBLE");
		review(withdrawnFollower, store1, "4.0", "VISIBLE");
		review(hiddenOnlyFollower, store1, "4.0", "HIDDEN");
		follow(activeFollower, author);
		follow(noReviewFollower, author);
		follow(withdrawnFollower, author);
		follow(hiddenOnlyFollower, author);

		List<ReviewFollowerCountRow> rows = mapper.findFollowerCounts();

		ReviewFollowerCountRow row = rows.stream().filter(r -> r.getMemberId() == author).findFirst().orElseThrow();
		assertThat(row.getFollowerCount()).isEqualTo(1);
	}

	@Test
	@DisplayName("세 테이블을 UPSERT 하고 같은 키를 다시 넣으면 갱신된다. 분포는 JSON 으로 저장된다")
	void upsertScoreTables() {
		long reviewId = review(author, store1, "4.5", "VISIBLE");
		LocalDateTime runAt = LocalDateTime.now().withNano(0);

		mapper.upsertReviewerStats(List.of(stat(author, "3.500")), runAt);
		mapper.upsertReviewerStats(List.of(stat(author, "3.600")), runAt);
		mapper.upsertReviewerExpertise(List.of(new ReviewerExpertiseUpsertRow(author, categoryId, 1,
			new BigDecimal("0.500"))), runAt);
		mapper.upsertReviewWeights(List.of(new ReviewWeightUpsertRow(reviewId, new BigDecimal("4.321"),
			new BigDecimal("1.234"), new BigDecimal("0.500"))), runAt);

		Map<String, Object> saved = jdbc.queryForMap("SELECT * FROM reviewer_stat WHERE member_id = ?", author);
		assertThat((BigDecimal)saved.get("avg_rating")).isEqualByComparingTo("3.600");
		assertThat(saved.get("rating_dist").toString()).contains("\"4.5-5.0\": 1");
		Map<String, Object> weight = jdbc.queryForMap("SELECT * FROM review_weight WHERE review_id = ?", reviewId);
		assertThat((BigDecimal)weight.get("adjusted_rating")).isEqualByComparingTo("4.321");
		assertThat((BigDecimal)weight.get("burst_factor")).isEqualByComparingTo("0.500");
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM reviewer_expertise WHERE member_id = ?",
			Integer.class, author)).isEqualTo(1);
	}

	private ReviewerStatUpsertRow stat(long member, String avg) {
		return ReviewerStatUpsertRow.builder().memberId(member).reviewCount(1).avgRating(new BigDecimal(avg))
			.shrunkAvg(new BigDecimal("3.400")).biasOffset(BigDecimal.ZERO).followerCount(0)
			.followerFactor(BigDecimal.ONE).discrimination(BigDecimal.ONE).agreement(BigDecimal.ONE)
			.comparableCount(0).ratingDist("{\"1.0-1.4\":0,\"1.5-1.9\":0,\"2.0-2.4\":0,\"2.5-2.9\":0,"
				+ "\"3.0-3.4\":0,\"3.5-3.9\":0,\"4.0-4.4\":0,\"4.5-5.0\":1}").build();
	}

	@Test
	@DisplayName("AC-006-04: 이번 실행에서 갱신되지 않은 행은 세 테이블에서 지워진다")
	void deleteStaleRows() {
		long reviewId = review(author, store1, "4.5", "VISIBLE");
		LocalDateTime runAt = LocalDateTime.now().withNano(0);
		mapper.upsertReviewerStats(List.of(stat(author, "3.500")), OLD);
		mapper.upsertReviewerExpertise(List.of(new ReviewerExpertiseUpsertRow(author, categoryId, 1,
			new BigDecimal("0.500"))), OLD);
		mapper.upsertReviewWeights(List.of(new ReviewWeightUpsertRow(reviewId, new BigDecimal("4.000"),
			BigDecimal.ONE, BigDecimal.ONE)), OLD);

		mapper.deleteStaleReviewerStats(runAt);
		mapper.deleteStaleReviewerExpertise(runAt);
		mapper.deleteStaleReviewWeights(runAt);

		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM reviewer_stat WHERE member_id = ?", Integer.class,
			author)).isZero();
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM reviewer_expertise WHERE member_id = ?",
			Integer.class, author)).isZero();
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM review_weight WHERE review_id = ?", Integer.class,
			reviewId)).isZero();
	}

	@Test
	@DisplayName("AC-007-03: 가게 집계는 반영 리뷰만 센다(숨김·탈퇴 회원 제외). 가중치 없는 새 리뷰는 건수·단순 평균에만 들어간다")
	void findStoreScoreAggregates() {
		long r1 = review(author, store1, "4.0", "VISIBLE");
		long r2 = review(activeFollower, store1, "5.0", "VISIBLE");
		long hidden = review(noReviewFollower, store1, "1.0", "HIDDEN");
		long withdrawn = review(withdrawnFollower, store1, "1.0", "VISIBLE");
		review(hiddenOnlyFollower, store1, "2.0", "VISIBLE");
		weight(r1, "3.800", "2.000");
		weight(r2, "4.800", "1.000");
		weight(hidden, "1.000", "1.000");
		weight(withdrawn, "1.000", "1.000");

		ReviewStoreScoreAggregateRow agg = mapper.findStoreScoreAggregates().stream()
			.filter(a -> a.getStoreId() == store1).findFirst().orElseThrow();

		assertThat(agg.getReviewCount()).isEqualTo(3);
		assertThat(agg.getReviewerCount()).isEqualTo(3);
		assertThat(agg.getWeightSum()).isEqualTo(3.0);
		assertThat(agg.getWeightedSum()).isCloseTo(2.0 * 3.8 + 1.0 * 4.8, within(0.0001));
		assertThat(agg.getRawAvg()).isCloseTo(11.0 / 3, within(0.0001));
		assertThat(mapper.findCountedReviewAverage()).isNotNull();
	}

	@Test
	@DisplayName("한 가게 집계: 가중치가 없어도 건수·평균이 나오고, 반영 리뷰가 없으면 null 이다")
	void findStoreScoreAggregate() {
		review(author, store1, "4.0", "VISIBLE");
		review(activeFollower, store1, "5.0", "VISIBLE");
		review(noReviewFollower, store2, "1.0", "HIDDEN");

		ReviewStoreScoreAggregateRow agg = mapper.findStoreScoreAggregate(store1);

		assertThat(mapper.lockStore(store1)).isEqualTo(store1);
		assertThat(agg.getReviewCount()).isEqualTo(2);
		assertThat(agg.getRawAvg()).isEqualTo(4.5);
		assertThat(agg.getWeightSum()).isZero();
		assertThat(mapper.findStoreScoreAggregate(store2)).isNull();
	}

	@Test
	@DisplayName("AC-007-05·10: store_score 를 UPSERT 하고 갱신되지 않은 가게 행은 지운다")
	void upsertAndDeleteStaleStoreScores() {
		LocalDateTime runAt = LocalDateTime.now().withNano(0);
		mapper.upsertStoreScores(List.of(
			new ReviewStoreScoreUpsertRow(store1, new BigDecimal("4.100"), 3, 3, new BigDecimal("3.000")),
			new ReviewStoreScoreUpsertRow(store2, new BigDecimal("3.000"), 1, 1, new BigDecimal("1.000"))), OLD);
		mapper.upsertStoreScores(List.of(
			new ReviewStoreScoreUpsertRow(store1, new BigDecimal("4.250"), 4, 4, new BigDecimal("4.000"))), runAt);

		mapper.deleteStaleStoreScores(runAt);

		Map<String, Object> saved = jdbc.queryForMap("SELECT * FROM store_score WHERE store_id = ?", store1);
		assertThat((BigDecimal)saved.get("weighted_score")).isEqualByComparingTo("4.250");
		assertThat(saved.get("review_count")).isEqualTo(4);
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM store_score WHERE store_id = ?", Integer.class,
			store2)).isZero();
		assertThat(jdbc.queryForList("SHOW COLUMNS FROM store_score").stream().map(c -> c.get("Field")))
			.doesNotContain("avg_rating", "rating_dist");
	}
}
