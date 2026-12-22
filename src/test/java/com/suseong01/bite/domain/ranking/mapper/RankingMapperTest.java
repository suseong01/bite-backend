package com.suseong01.bite.domain.ranking.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;

import com.suseong01.bite.domain.ranking.dto.RankingAreaCandidateRow;
import com.suseong01.bite.domain.ranking.dto.RankingCandidateRow;
import com.suseong01.bite.domain.ranking.dto.RankingInsertRow;
import com.suseong01.bite.domain.ranking.dto.RankingKeywordCountRow;
import com.suseong01.bite.domain.ranking.dto.RankingKeywordInsertRow;
import com.suseong01.bite.domain.ranking.dto.RankingRankRow;
import com.suseong01.bite.domain.ranking.dto.RankingTrendKeywordRow;
import com.suseong01.bite.domain.ranking.dto.RankingTrendRankRow;
import com.suseong01.bite.domain.ranking.dto.RankingTrendStoreRow;
import com.suseong01.bite.domain.ranking.dto.RankingType;

/**
 * 랭킹 후보·트렌드·키워드 조회와 ranking·trend_keyword 쓰기 SQL 확인. FUNC-RANKING-001, FUNC-RANKING-002
 * 실행 중인 MySQL이 필요하다. MyBatis 계층만 띄우며(@MybatisTest), 테스트에서 넣은 데이터는 롤백된다.
 * 이미 들어 있는 데이터가 섞여 있을 수 있어 이 테스트가 만든 가게·지역만 골라 확인한다.
 */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class RankingMapperTest {

	private static final LocalDateTime FROM = LocalDateTime.of(2020, 1, 8, 0, 0);
	private static final LocalDateTime TO = LocalDateTime.of(2020, 1, 15, 0, 0);
	private static final LocalDateTime IN_RANGE = LocalDateTime.of(2020, 1, 10, 12, 0);
	private static final LocalDate DAY = LocalDate.of(2020, 1, 15);

	@Autowired
	private RankingMapper mapper;

	@Autowired
	private JdbcTemplate jdbc;

	private int categoryId;
	private int sidoId;
	private int sigunguId;
	private long active;
	private long withdrawn;
	private long openStore;
	private long suspendedStore;
	private long closedStore;
	private long fewReviewsStore;
	private long noScoreStore;

	@BeforeEach
	void setUp() {
		categoryId = (int)insert("INSERT INTO category (name, kind) VALUES ('랭킹매퍼테스트분야', 'BASE')");
		sidoId = (int)insert("INSERT INTO region (name, level) VALUES ('랭킹매퍼시도', 'SIDO')");
		sigunguId = (int)insert("INSERT INTO region (name, level, parent_id) VALUES ('랭킹매퍼구', 'SIGUNGU', "
			+ sidoId + ")");
		active = member("rk-active@test.local", "랭킹작성자", "ACTIVE");
		withdrawn = member("rk-withdrawn@test.local", "랭킹탈퇴자", "WITHDRAWN");
		openStore = store("RK-OPEN", "OPEN");
		suspendedStore = store("RK-SUSPENDED", "SUSPENDED");
		closedStore = store("RK-CLOSED", "CLOSED");
		fewReviewsStore = store("RK-FEW", "OPEN");
		noScoreStore = store("RK-NOSCORE", "OPEN");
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

	private long store(String sourceKey, String status) {
		return insert("INSERT INTO store (source_key, name, category_id, region_id, status, synced_at) VALUES ('"
			+ sourceKey + "', '랭킹가게" + sourceKey + "', " + categoryId + ", " + sigunguId + ", '" + status
			+ "', NOW())");
	}

	private void score(long storeId, String weighted, int reviewCount, int reviewerCount) {
		jdbc.update("INSERT INTO store_score (store_id, weighted_score, review_count, reviewer_count, weight_sum, "
			+ "calculated_at) VALUES (?, ?, ?, ?, 1, NOW())", storeId, weighted == null ? null : new BigDecimal(weighted),
			reviewCount, reviewerCount);
	}

	private long review(long member, long store, String status, LocalDateTime createdAt) {
		return insert("INSERT INTO review (member_id, store_id, rating, content, location_verified_by, status, "
			+ "created_at) VALUES (" + member + ", " + store + ", 4.0, '맛있다', 'GPS', '" + status + "', '" + createdAt
			+ "')");
	}

	private void menu(long reviewId, String name) {
		jdbc.update("INSERT INTO review_menu (review_id, menu_name) VALUES (?, ?)", reviewId, name);
	}

	private long member2(int n) {
		return member("rk-extra" + n + "@test.local", "랭킹추가" + n, "ACTIVE");
	}

	@Test
	@DisplayName("AC-001-01·02·03: 영업 중·휴업 가게 중 기준을 넘는 가게만 후보다. 폐업·기준 미달·점수 없음은 빠진다")
	void findCandidates() {
		score(openStore, "4.200", 10, 8);
		score(suspendedStore, "4.100", 12, 9);
		score(closedStore, "4.900", 50, 40);
		score(fewReviewsStore, "4.800", 9, 8);
		score(noScoreStore, null, 20, 20);

		List<RankingCandidateRow> rows = mapper.findCandidates(10, 8).stream()
			.filter(r -> r.getRegionId() == sigunguId).toList();

		assertThat(rows).extracting(RankingCandidateRow::getStoreId).containsExactlyInAnyOrder(openStore, suspendedStore);
		RankingCandidateRow row = rows.stream().filter(r -> r.getStoreId() == openStore).findFirst().orElseThrow();
		assertThat(row.getCategoryId()).isEqualTo(categoryId);
		assertThat(row.getSpecialtyCategoryId()).isNull();
		assertThat(row.getSidoId()).isEqualTo(sidoId);
		assertThat(row.getWeightedScore()).isEqualByComparingTo("4.200");
		assertThat(row.getReviewCount()).isEqualTo(10);
	}

	@Test
	@DisplayName("AC-001-04: 기준값을 낮추면 낮춘 기준으로 후보가 늘어난다")
	void thresholdsComeFromArguments() {
		score(fewReviewsStore, "4.800", 9, 8);

		assertThat(mapper.findCandidates(10, 8).stream().filter(r -> r.getRegionId() == sigunguId)).isEmpty();
		assertThat(mapper.findCandidates(9, 8).stream().filter(r -> r.getRegionId() == sigunguId))
			.extracting(RankingCandidateRow::getStoreId).containsExactly(fewReviewsStore);
	}

	@Test
	@DisplayName("트렌드: 기간 안의 반영 리뷰만 영업 중 가게별로 센다. 숨김·탈퇴 작성자·기간 밖·폐업 가게는 뺀다")
	void findTrendStoreCounts() {
		score(openStore, "4.200", 10, 8);
		review(active, openStore, "VISIBLE", IN_RANGE);
		review(member2(1), openStore, "VISIBLE", FROM);
		review(member2(2), openStore, "HIDDEN", IN_RANGE);
		review(withdrawn, openStore, "VISIBLE", IN_RANGE);
		review(member2(3), openStore, "VISIBLE", TO);
		review(member2(4), openStore, "VISIBLE", FROM.minusSeconds(1));
		review(active, suspendedStore, "VISIBLE", IN_RANGE);
		review(active, closedStore, "VISIBLE", IN_RANGE);

		List<RankingTrendStoreRow> rows = mapper.findTrendStoreCounts(FROM, TO).stream()
			.filter(r -> r.getRegionId() == sigunguId).toList();

		assertThat(rows).extracting(RankingTrendStoreRow::getStoreId).containsExactlyInAnyOrder(openStore,
			suspendedStore);
		RankingTrendStoreRow open = rows.stream().filter(r -> r.getStoreId() == openStore).findFirst().orElseThrow();
		assertThat(open.getNewReviewCount()).isEqualTo(2);
		assertThat(open.getSidoId()).isEqualTo(sidoId);
		assertThat(open.getWeightedScore()).isEqualByComparingTo("4.200");
		RankingTrendStoreRow suspended = rows.stream().filter(r -> r.getStoreId() == suspendedStore).findFirst()
			.orElseThrow();
		assertThat(suspended.getWeightedScore()).isNull();
	}

	@Test
	@DisplayName("키워드(MENU): 공백 제거·소문자로 묶고 원래 표기별로 센다. 반영 리뷰만 센다")
	void findMenuKeywordCounts() {
		long r1 = review(active, openStore, "VISIBLE", IN_RANGE);
		menu(r1, "Ramen");
		long r2 = review(member2(1), openStore, "VISIBLE", IN_RANGE);
		menu(r2, "ra men");
		long r3 = review(member2(2), openStore, "VISIBLE", IN_RANGE);
		menu(r3, "Ramen");
		long hidden = review(member2(3), openStore, "HIDDEN", IN_RANGE);
		menu(hidden, "Ramen");
		long outOfRange = review(member2(4), openStore, "VISIBLE", TO);
		menu(outOfRange, "Ramen");

		List<RankingKeywordCountRow> rows = mapper.findMenuKeywordCounts(FROM, TO).stream()
			.filter(r -> r.getRegionId() == sigunguId).toList();

		assertThat(rows).extracting(RankingKeywordCountRow::getNormalized).containsOnly("ramen");
		assertThat(rows).extracting(RankingKeywordCountRow::getKeyword).containsExactlyInAnyOrder("Ramen", "ra men");
		assertThat(rows.stream().filter(r -> r.getKeyword().equals("Ramen")).findFirst().orElseThrow()
			.getReviewCount()).isEqualTo(2);
		assertThat(rows.get(0).getKeywordType()).isEqualTo("MENU");
		assertThat(rows.get(0).getThemeId()).isNull();
		assertThat(rows.get(0).getSidoId()).isEqualTo(sidoId);
	}

	@Test
	@DisplayName("키워드(THEME): 활성 테마에 속한 가게의 리뷰를 테마별로 센다. 비활성 테마는 뺀다")
	void findThemeKeywordCounts() {
		int activeTheme = (int)insert("INSERT INTO theme (name, is_active) VALUES ('랭킹테스트활성테마', 1)");
		int inactiveTheme = (int)insert("INSERT INTO theme (name, is_active) VALUES ('랭킹테스트비활성테마', 0)");
		jdbc.update("INSERT INTO theme_store (theme_id, store_id) VALUES (?, ?)", activeTheme, openStore);
		jdbc.update("INSERT INTO theme_store (theme_id, store_id) VALUES (?, ?)", inactiveTheme, openStore);
		review(active, openStore, "VISIBLE", IN_RANGE);
		review(member2(1), openStore, "VISIBLE", IN_RANGE);
		review(member2(2), suspendedStore, "VISIBLE", IN_RANGE);

		List<RankingKeywordCountRow> rows = mapper.findThemeKeywordCounts(FROM, TO).stream()
			.filter(r -> r.getRegionId() == sigunguId).toList();

		assertThat(rows).hasSize(1);
		assertThat(rows.get(0).getKeywordType()).isEqualTo("THEME");
		assertThat(rows.get(0).getKeyword()).isEqualTo("랭킹테스트활성테마");
		assertThat(rows.get(0).getThemeId()).isEqualTo(activeTheme);
		assertThat(rows.get(0).getReviewCount()).isEqualTo(2);
	}

	@Test
	@DisplayName("AC-002-06·08: 랭킹을 넣고, 기준일 행을 지우고, 기준일보다 오래된 행만 지운다")
	void insertAndDeleteRankings() {
		mapper.insertRankings(DAY.minusDays(8), List.of(
			new RankingInsertRow(RankingType.REALTIME, sigunguId, 0, 1, openStore, new BigDecimal("4.200"), 10)));
		mapper.insertRankings(DAY, List.of(
			new RankingInsertRow(RankingType.REALTIME, sigunguId, 0, 1, openStore, new BigDecimal("4.200"), 10),
			new RankingInsertRow(RankingType.REALTIME, sigunguId, 0, 2, suspendedStore, new BigDecimal("4.100"), 12),
			new RankingInsertRow(RankingType.TREND, sigunguId, 0, 1, openStore, null, 3)));
		assertThat(countRankings(DAY)).isEqualTo(3);

		mapper.deleteRankingsBefore(DAY.minusDays(7));
		assertThat(countRankings(DAY.minusDays(8))).isZero();
		assertThat(countRankings(DAY)).isEqualTo(3);

		mapper.deleteRankingsByDate(DAY);
		assertThat(countRankings(DAY)).isZero();
	}

	@Test
	@DisplayName("AC-002-05·06·08: 트렌드 키워드를 넣고 기준일·오래된 행을 지운다")
	void insertAndDeleteTrendKeywords() {
		int themeId = (int)insert("INSERT INTO theme (name, is_active) VALUES ('랭킹테스트키워드테마', 1)");
		mapper.insertTrendKeywords(DAY.minusDays(8), List.of(
			new RankingKeywordInsertRow(sigunguId, 1, "MENU", "라멘", null, 3)));
		mapper.insertTrendKeywords(DAY, List.of(
			new RankingKeywordInsertRow(sigunguId, 1, "THEME", "연말 모임", themeId, 5),
			new RankingKeywordInsertRow(sigunguId, 2, "MENU", "라멘", null, 4)));
		assertThat(countKeywords(DAY)).isEqualTo(2);
		assertThat(jdbc.queryForObject("SELECT theme_id FROM trend_keyword WHERE trend_date = ? AND region_id = ? "
			+ "AND rank_no = 1", Integer.class, DAY, sigunguId)).isEqualTo(themeId);

		mapper.deleteTrendKeywordsBefore(DAY.minusDays(7));
		assertThat(countKeywords(DAY.minusDays(8))).isZero();

		mapper.deleteTrendKeywordsByDate(DAY);
		assertThat(countKeywords(DAY)).isZero();
	}

	/** 개발 DB 의 실제 랭킹일보다 항상 나중이라 이 테스트의 랭킹이 "최신"이 된다 */
	private static final LocalDate LATEST = LocalDate.of(2099, 1, 1);

	private void ranking(String type, LocalDate date, int regionId, int category, int rankNo, long storeId) {
		jdbc.update("INSERT INTO ranking (ranking_type, ranking_date, region_id, category_id, rank_no, store_id, "
			+ "weighted_score, review_count) VALUES (?, ?, ?, ?, ?, ?, 4.000, 10)", type, date, regionId, category,
			rankNo, storeId);
	}

	@Test
	@DisplayName("조회: 가장 최근 REALTIME 기준일과 그보다 앞선 직전 기준일을 구한다(TREND 행은 무시)")
	void findLatestAndPreviousRankingDate() {
		ranking("REALTIME", LATEST.minusDays(1), sigunguId, 0, 1, openStore);
		ranking("REALTIME", LATEST, sigunguId, 0, 1, openStore);
		ranking("TREND", LATEST.plusDays(1), sigunguId, 0, 1, openStore);

		assertThat(mapper.findLatestRankingDate()).isEqualTo(LATEST);
		assertThat(mapper.findPreviousRankingDate(LATEST)).isEqualTo(LATEST.minusDays(1));
		// 이 테스트의 가장 이른 기준일 앞에는 (빈 DB 면) 직전 기준일이 없다
		LocalDate beforeEarliest = mapper.findPreviousRankingDate(LATEST.minusDays(1));
		assertThat(beforeEarliest == null || beforeEarliest.isBefore(LATEST.minusDays(1))).isTrue();
	}

	@Test
	@DisplayName("조회: 기준일·지역·카테고리의 REALTIME 순위를 limit 위까지 순위 오름차순으로 읽는다")
	void findRankings() {
		ranking("REALTIME", LATEST, sigunguId, 0, 2, suspendedStore);
		ranking("REALTIME", LATEST, sigunguId, 0, 1, openStore);
		ranking("REALTIME", LATEST, sigunguId, 0, 11, closedStore);
		ranking("REALTIME", LATEST, sigunguId, categoryId, 1, suspendedStore);
		ranking("REALTIME", LATEST, sidoId, 0, 1, closedStore);
		ranking("TREND", LATEST, sigunguId, 0, 1, closedStore);
		ranking("REALTIME", LATEST.minusDays(1), sigunguId, 0, 1, closedStore);

		List<RankingRankRow> top10 = mapper.findRankings(LATEST, sigunguId, 0, 10);
		List<RankingRankRow> top100 = mapper.findRankings(LATEST, sigunguId, 0, 100);

		assertThat(top10).extracting(RankingRankRow::getRankNo).containsExactly(1, 2);
		assertThat(top10).extracting(RankingRankRow::getStoreId).containsExactly(openStore, suspendedStore);
		assertThat(top100).extracting(RankingRankRow::getRankNo).containsExactly(1, 2, 11);
		assertThat(mapper.findRankings(LATEST, sigunguId, categoryId, 10)).hasSize(1);
		assertThat(mapper.findRankings(LATEST, sigunguId, 12345, 10)).isEmpty();
	}

	@Test
	@DisplayName("조회: 지역·카테고리 이름을 찾고 없으면 null 이다")
	void findNames() {
		assertThat(mapper.findRegionName(sigunguId)).isEqualTo("랭킹매퍼구");
		assertThat(mapper.findRegionName(-1)).isNull();
		assertThat(mapper.findCategoryName(categoryId)).isEqualTo("랭킹매퍼테스트분야");
		assertThat(mapper.findCategoryName(-1)).isNull();
	}

	@Test
	@DisplayName("조회: 기준일에 시작한 RANKING 성공 이력의 가장 늦은 완료 시각을 구한다. 실패·다른 작업·다른 날은 뺀다")
	void findRankingFinishedAt() {
		LocalDateTime day = LATEST.atStartOfDay();
		history("RANKING", "SUCCESS", day.plusHours(2), day.plusHours(2).plusMinutes(5));
		history("RANKING", "SUCCESS", day.plusHours(5), day.plusHours(5).plusMinutes(1));
		history("RANKING", "FAILED", day.plusHours(8), day.plusHours(8).plusMinutes(1));
		history("STORE_SCORE", "SUCCESS", day.plusHours(9), day.plusHours(9).plusMinutes(1));
		history("RANKING", "SUCCESS", day.minusDays(1).plusHours(2), day.minusDays(1).plusHours(3));
		history("RANKING", "SUCCESS", day.plusDays(1).plusHours(2), day.plusDays(1).plusHours(3));

		assertThat(mapper.findRankingFinishedAt(LATEST)).isEqualTo(day.plusHours(5).plusMinutes(1));
		assertThat(mapper.findRankingFinishedAt(LATEST.plusDays(30))).isNull();
	}

	private void history(String jobName, String status, LocalDateTime startedAt, LocalDateTime finishedAt) {
		jdbc.update("INSERT INTO batch_job_history (job_name, status, started_at, finished_at) VALUES (?, ?, ?, ?)",
			jobName, status, startedAt, finishedAt);
	}

	private int countRankings(LocalDate date) {
		return jdbc.queryForObject("SELECT COUNT(*) FROM ranking WHERE ranking_date = ? AND region_id = ?",
			Integer.class, date, sigunguId);
	}

	private int countKeywords(LocalDate date) {
		return jdbc.queryForObject("SELECT COUNT(*) FROM trend_keyword WHERE trend_date = ? AND region_id = ?",
			Integer.class, date, sigunguId);
	}

	@Test
	@DisplayName("동네 후보는 시도·시군구 안의 기준 충족 가게를 평점 순으로 주고 카테고리로 거른다")
	void findAreaCandidates() {
		score(openStore, "4.200", 10, 8);
		score(suspendedStore, "4.600", 12, 9);
		score(closedStore, "4.900", 50, 40);
		score(fewReviewsStore, "4.800", 9, 8);

		assertThat(mapper.findAreaCandidates(sigunguId, 0, 10, 8)).extracting(RankingAreaCandidateRow::getStoreId)
			.containsExactly(suspendedStore, openStore);
		assertThat(mapper.findAreaCandidates(sidoId, categoryId, 10, 8)).extracting(RankingAreaCandidateRow::getRegionId)
			.containsExactly(sigunguId, sigunguId);
		assertThat(mapper.findAreaCandidates(sidoId, categoryId + 100000, 10, 8)).isEmpty();
		assertThat(mapper.findRegion(sigunguId).getSidoName()).isEqualTo("랭킹매퍼시도");
		assertThat(mapper.findRegion(sidoId).getSidoName()).isEqualTo("랭킹매퍼시도");
	}

	@Test
	@DisplayName("FUNC-RANKING-010: TREND 순위와 키워드를 기준일·지역으로 순위 순으로 읽는다")
	void findTrend() {
		LocalDate day = LocalDate.of(2099, 1, 2);
		mapper.insertRankings(day.minusDays(1), List.of(new RankingInsertRow(RankingType.TREND, sigunguId, 0, 1,
			openStore, new BigDecimal("4.100"), 3)));
		mapper.insertRankings(day, List.of(
			new RankingInsertRow(RankingType.TREND, sigunguId, 0, 2, suspendedStore, null, 5),
			new RankingInsertRow(RankingType.TREND, sigunguId, 0, 1, openStore, new BigDecimal("4.200"), 7)));
		mapper.insertTrendKeywords(day,
			List.of(new RankingKeywordInsertRow(sigunguId, 1, "MENU", "하이볼", null, 12)));

		assertThat(mapper.findLatestTrendDate()).isEqualTo(day);
		assertThat(mapper.findPreviousTrendDate(day)).isEqualTo(day.minusDays(1));
		assertThat(mapper.findTrendRankings(day, sigunguId)).extracting(RankingTrendRankRow::getStoreId,
			RankingTrendRankRow::getNewReviewCount).containsExactly(tuple(openStore, 7), tuple(suspendedStore, 5));
		assertThat(mapper.findTrendKeywords(day, sigunguId)).extracting(RankingTrendKeywordRow::getKeyword)
			.containsExactly("하이볼");
	}
}
