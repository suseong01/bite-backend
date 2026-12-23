package com.suseong01.bite.domain.ranking.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.suseong01.bite.domain.ranking.dto.RankingCandidateRow;
import com.suseong01.bite.domain.ranking.dto.RankingInsertRow;
import com.suseong01.bite.domain.ranking.dto.RankingTrendStoreRow;
import com.suseong01.bite.domain.ranking.dto.RankingType;

/**
 * 랭킹·트렌드 순위 규칙. FUNC-RANKING-002 (AC-RANKING-002-01~04)
 */
class RankingCalculatorTest {

	private static final int SEOUL = 2;
	private static final int GANGNAM = 20;
	private static final int JONGNO = 21;
	private static final int BUSAN = 3;
	private static final int BUSAN_HAEUNDAE = 30;

	private final RankingCalculator calculator = new RankingCalculator();

	private static RankingCandidateRow candidate(long storeId, int categoryId, Integer specialty, int regionId,
		int sidoId, String score, int reviewCount) {
		return new RankingCandidateRow(storeId, categoryId, specialty, regionId, sidoId, new BigDecimal(score),
			reviewCount);
	}

	private static List<RankingInsertRow> scope(List<RankingInsertRow> rows, int regionId, int categoryId) {
		return rows.stream().filter(r -> r.getRegionId() == regionId && r.getCategoryId() == categoryId).toList();
	}

	private static List<Long> storeIds(List<RankingInsertRow> rows) {
		return rows.stream().map(RankingInsertRow::getStoreId).toList();
	}

	@Test
	@DisplayName("AC-002-03: 가중 평점 → 리뷰 수 → 가게 ID 큰 순으로 앞선다")
	void ordersByScoreThenReviewCountThenStoreId() {
		List<RankingInsertRow> rows = calculator.realtime(List.of(
			candidate(1, 1, null, GANGNAM, SEOUL, "4.100", 50),
			candidate(2, 1, null, GANGNAM, SEOUL, "4.500", 10),
			candidate(3, 1, null, GANGNAM, SEOUL, "4.100", 80),
			candidate(4, 1, null, GANGNAM, SEOUL, "4.100", 50)));

		List<RankingInsertRow> national = scope(rows, RankingRegions.NATIONAL, 0);

		assertThat(storeIds(national)).containsExactly(2L, 3L, 4L, 1L);
		assertThat(national).extracting(RankingInsertRow::getRankNo).containsExactly(1, 2, 3, 4);
		assertThat(national.get(0).getRankingType()).isEqualTo(RankingType.REALTIME);
		assertThat(national.get(0).getWeightedScore()).isEqualByComparingTo("4.500");
		assertThat(national.get(0).getReviewCount()).isEqualTo(10);
	}

	@Test
	@DisplayName("AC-002-02: 상위 지역은 하위 지역을 합산하고 각 지역은 자기 가게만 담는다")
	void higherRegionsIncludeLowerOnes() {
		List<RankingInsertRow> rows = calculator.realtime(List.of(
			candidate(1, 1, null, GANGNAM, SEOUL, "4.0", 20),
			candidate(2, 1, null, JONGNO, SEOUL, "4.6", 20),
			candidate(3, 1, null, BUSAN_HAEUNDAE, BUSAN, "4.3", 20)));

		assertThat(storeIds(scope(rows, RankingRegions.NATIONAL, 0))).containsExactly(2L, 3L, 1L);
		assertThat(storeIds(scope(rows, SEOUL, 0))).containsExactly(2L, 1L);
		assertThat(storeIds(scope(rows, GANGNAM, 0))).containsExactly(1L);
		assertThat(storeIds(scope(rows, BUSAN, 0))).containsExactly(3L);
	}

	@Test
	@DisplayName("가게가 시도 단위 지역에 있으면 시도 랭킹에 한 번만 들어간다")
	void storeInSidoRegionIsCountedOnce() {
		List<RankingInsertRow> rows = calculator.realtime(List.of(candidate(1, 1, null, BUSAN, BUSAN, "4.0", 20)));

		assertThat(scope(rows, BUSAN, 0)).hasSize(1);
		assertThat(scope(rows, RankingRegions.NATIONAL, 0)).hasSize(1);
	}

	@Test
	@DisplayName("FUNC-COMMON-002: 기본 카테고리가 달라도 같은 특화 카테고리는 한 랭킹으로 모인다")
	void sameSpecialtyAcrossBaseCategories() {
		List<RankingInsertRow> rows = calculator.realtime(List.of(
			candidate(1, 3, 15, GANGNAM, SEOUL, "4.0", 20),
			candidate(2, 4, 15, GANGNAM, SEOUL, "4.2", 20)));

		assertThat(storeIds(scope(rows, SEOUL, 15))).containsExactly(2L, 1L);
		assertThat(storeIds(scope(rows, SEOUL, 3))).containsExactly(1L);
		assertThat(storeIds(scope(rows, SEOUL, 4))).containsExactly(2L);
	}

	@Test
	@DisplayName("전체(0)·기본 카테고리·특화 카테고리 랭킹에 각각 들어간다")
	void splitsByCategories() {
		List<RankingInsertRow> rows = calculator.realtime(List.of(
			candidate(1, 5, 15, GANGNAM, SEOUL, "4.0", 20),
			candidate(2, 5, null, GANGNAM, SEOUL, "4.2", 20),
			candidate(3, 6, null, GANGNAM, SEOUL, "4.4", 20)));

		assertThat(storeIds(scope(rows, SEOUL, 0))).containsExactly(3L, 2L, 1L);
		assertThat(storeIds(scope(rows, SEOUL, 5))).containsExactly(2L, 1L);
		assertThat(storeIds(scope(rows, SEOUL, 6))).containsExactly(3L);
		assertThat(storeIds(scope(rows, SEOUL, 15))).containsExactly(1L);
	}

	@Test
	@DisplayName("AC-002-01: 조합마다 최대 100개만 담고 낮은 쪽이 빠진다")
	void keepsOnlyTop100() {
		List<RankingCandidateRow> candidates = new ArrayList<>();
		for (int i = 1; i <= 120; i++) {
			candidates.add(candidate(i, 1, null, GANGNAM, SEOUL, "3." + String.format("%03d", i), 20));
		}

		List<RankingInsertRow> national = scope(calculator.realtime(candidates), RankingRegions.NATIONAL, 0);

		assertThat(national).hasSize(100);
		assertThat(national.get(0).getStoreId()).isEqualTo(120L);
		assertThat(national.get(99).getStoreId()).isEqualTo(21L);
		assertThat(national.get(99).getRankNo()).isEqualTo(100);
	}

	@Test
	@DisplayName("후보가 없으면 빈 목록이다")
	void emptyCandidatesGiveNoRows() {
		assertThat(calculator.realtime(List.of())).isEmpty();
		assertThat(calculator.trend(List.of())).isEmpty();
	}

	@Test
	@DisplayName("AC-002-04: 트렌드는 지역별 상위 10개이고 review_count 에 새 리뷰 수가 들어간다")
	void trendKeepsTop10WithNewReviewCount() {
		List<RankingTrendStoreRow> stores = new ArrayList<>();
		for (int i = 1; i <= 15; i++) {
			stores.add(new RankingTrendStoreRow((long)i, GANGNAM, SEOUL, i, new BigDecimal("4.000")));
		}

		List<RankingInsertRow> national = scope(calculator.trend(stores), RankingRegions.NATIONAL, 0);

		assertThat(national).hasSize(10);
		assertThat(national.get(0).getStoreId()).isEqualTo(15L);
		assertThat(national.get(0).getReviewCount()).isEqualTo(15);
		assertThat(national.get(0).getRankingType()).isEqualTo(RankingType.TREND);
		assertThat(national.get(9).getStoreId()).isEqualTo(6L);
	}

	@Test
	@DisplayName("트렌드 동점은 가중 평점 높은 순, 평점이 없으면 맨 뒤, 그다음 가게 ID 큰 순이다")
	void trendTieBreaks() {
		List<RankingInsertRow> rows = calculator.trend(List.of(
			new RankingTrendStoreRow(1L, GANGNAM, SEOUL, 5, null),
			new RankingTrendStoreRow(2L, GANGNAM, SEOUL, 5, new BigDecimal("3.500")),
			new RankingTrendStoreRow(3L, GANGNAM, SEOUL, 5, new BigDecimal("4.500")),
			new RankingTrendStoreRow(4L, GANGNAM, SEOUL, 5, new BigDecimal("4.500"))));

		assertThat(storeIds(scope(rows, GANGNAM, 0))).containsExactly(4L, 3L, 2L, 1L);
		assertThat(scope(rows, GANGNAM, 0).get(3).getWeightedScore()).isNull();
	}
}
