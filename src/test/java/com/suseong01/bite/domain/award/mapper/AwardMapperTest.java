package com.suseong01.bite.domain.award.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;

import com.suseong01.bite.domain.award.dto.AwardGroupRow;
import com.suseong01.bite.domain.award.dto.AwardSelectionRow;

/**
 * BITE 100 선정·조회 SQL 확인. FUNC-AWARD-001, FUNC-AWARD-002, AC-AWARD-001-01·02·03·04, AC-AWARD-002-01·02·05
 * 실행 중인 MySQL이 필요하다. 넣은 데이터는 롤백되고, 개발 DB와 섞이지 않게 먼 미래의 연도·기준일을 쓴다.
 */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class AwardMapperTest {

	private static final LocalDate RANKING_DATE = LocalDate.of(2099, 1, 1);
	private static final LocalDateTime SELECTED_AT = LocalDateTime.of(2091, 1, 2, 4, 0, 0);
	private static final int YEAR = 2090;

	@Autowired
	private AwardMapper mapper;

	@Autowired
	private JdbcTemplate jdbc;

	private int regionId;
	private int categoryId;
	private int seq;

	@BeforeEach
	void setUp() {
		categoryId = (int) insertAndGetId("INSERT INTO category (name, kind) VALUES ('선정테스트분야', 'BASE')");
		regionId = (int) insertAndGetId("INSERT INTO region (name, level) VALUES ('선정테스트시도', 'SIDO')");
	}

	@Test
	@DisplayName("최신 기준일의 100위까지를 선정하고, 폐업 가게와 지난 기준일의 순위는 뺀다")
	void selectsTop100OfLatestDate() {
		long first = store("가게1", "OPEN");
		long closed = store("폐업가게", "CLOSED");
		long hundredth = store("가게100", "SUSPENDED");
		long outside = store("가게101", "OPEN");
		long old = store("지난가게", "OPEN");
		rank(RANKING_DATE, 1, first);
		rank(RANKING_DATE, 2, closed);
		rank(RANKING_DATE, 100, hundredth);
		rank(RANKING_DATE, 101, outside);
		rank(RANKING_DATE.minusDays(1), 3, old);

		assertThat(mapper.findLatestRankingDate()).isEqualTo(RANKING_DATE);
		assertThat(mapper.existsByYear(YEAR)).isFalse();
		int count = mapper.insertSelections(YEAR, RANKING_DATE, SELECTED_AT);

		assertThat(count).isEqualTo(2);
		assertThat(mapper.existsByYear(YEAR)).isTrue();
		assertThat(mapper.findSelections(YEAR, regionId, categoryId, 50, 0))
			.extracting(AwardSelectionRow::getStoreId)
			.containsExactlyInAnyOrder(first, hundredth);
	}

	@Test
	@DisplayName("직전 연도 같은 조합에 선정됐으면 연속 선정 횟수가 늘고, 건너뛴 해가 있으면 1 이다")
	void countsConsecutiveYears() {
		long consecutive = store("연속가게", "OPEN");
		long skipped = store("건너뛴가게", "OPEN");
		rank(RANKING_DATE, 1, consecutive);
		rank(RANKING_DATE, 2, skipped);
		award(YEAR - 1, consecutive, 2);
		award(YEAR - 2, skipped, 5);

		mapper.insertSelections(YEAR, RANKING_DATE, SELECTED_AT);

		assertThat(mapper.findSelections(YEAR, regionId, categoryId, 50, 0))
			.extracting(AwardSelectionRow::getStoreId, AwardSelectionRow::getConsecutiveYears)
			.containsExactlyInAnyOrder(org.assertj.core.groups.Tuple.tuple(consecutive, 3),
				org.assertj.core.groups.Tuple.tuple(skipped, 1));
	}

	@Test
	@DisplayName("같은 연도를 다시 넣으면 유일 키로 막힌다")
	void rejectsDuplicateYear() {
		rank(RANKING_DATE, 1, store("가게", "OPEN"));
		mapper.insertSelections(YEAR, RANKING_DATE, SELECTED_AT);

		assertThatThrownBy(() -> mapper.insertSelections(YEAR, RANKING_DATE, SELECTED_AT))
			.isInstanceOf(DuplicateKeyException.class);
	}

	@Test
	@DisplayName("명단은 가게 이름순이고 카드의 가게 수와 명단 수가 같다")
	void listsByNameWithCount() {
		long second = store("나가게", "OPEN");
		long first = store("가가게", "OPEN");
		rank(RANKING_DATE, 1, second);
		rank(RANKING_DATE, 2, first);
		mapper.insertSelections(YEAR, RANKING_DATE, SELECTED_AT);

		assertThat(mapper.findSelections(YEAR, regionId, categoryId, 50, 0))
			.extracting(AwardSelectionRow::getStoreId).containsExactly(first, second);
		assertThat(mapper.findSelections(YEAR, regionId, categoryId, 1, 1))
			.extracting(AwardSelectionRow::getStoreId).containsExactly(second);
		assertThat(mapper.countSelections(YEAR, regionId, categoryId)).isEqualTo(2);
		assertThat(mapper.findGroups(YEAR, regionId, null))
			.extracting(AwardGroupRow::getRegionName, AwardGroupRow::getCategoryName, AwardGroupRow::getStoreCount)
			.containsExactly(org.assertj.core.groups.Tuple.tuple("선정테스트시도", "선정테스트분야", 2));
	}

	@Test
	@DisplayName("연도는 최신순이고, 카드는 지역(전국 → 시도) → 분야(전체 먼저) 순이다")
	void ordersYearsAndGroups() {
		long storeId = store("가게", "OPEN");
		award(YEAR - 1, storeId, 1);
		award(YEAR, storeId, 2);
		insertAward(YEAR, regionId, 0, storeId, 1);
		// CI 의 DB 에는 지역 시드가 없어 전국 행을 직접 만든다
		int countryId = (int) insertAndGetId("INSERT INTO region (name, level) VALUES ('선정테스트전국', 'COUNTRY')");
		insertAward(YEAR, countryId, categoryId, storeId, 1);

		assertThat(mapper.findYears()).containsSubsequence(YEAR, YEAR - 1);
		assertThat(mapper.findGroups(YEAR, null, null))
			.extracting(AwardGroupRow::getRegionId, AwardGroupRow::getCategoryId)
			.containsExactly(org.assertj.core.groups.Tuple.tuple(countryId, categoryId),
				org.assertj.core.groups.Tuple.tuple(regionId, 0),
				org.assertj.core.groups.Tuple.tuple(regionId, categoryId));
		assertThat(mapper.findGroups(YEAR, null, 0)).extracting(AwardGroupRow::getCategoryName)
			.containsExactly("전체");
		assertThat(mapper.findGroups(YEAR - 5, null, null)).isEmpty();
	}

	private long store(String name, String status) {
		return insertAndGetId("INSERT INTO store (source_key, name, category_id, region_id, status, synced_at) "
			+ "VALUES (?, ?, ?, ?, ?, NOW())", "AW-" + ++seq, name, categoryId, regionId, status);
	}

	private void rank(LocalDate date, int rankNo, long storeId) {
		jdbc.update("INSERT INTO ranking (ranking_type, ranking_date, region_id, category_id, rank_no, store_id, "
			+ "review_count) VALUES ('REALTIME', ?, ?, ?, ?, ?, 1)", date, regionId, categoryId, rankNo, storeId);
	}

	private void award(int year, long storeId, int consecutiveYears) {
		insertAward(year, regionId, categoryId, storeId, consecutiveYears);
	}

	private void insertAward(int year, int region, int category, long storeId, int consecutiveYears) {
		jdbc.update("INSERT INTO bite100_award (award_year, region_id, category_id, store_id, consecutive_years) "
			+ "VALUES (?, ?, ?, ?, ?)", year, region, category, storeId, consecutiveYears);
	}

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
}
