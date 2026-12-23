package com.suseong01.bite.domain.ranking.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.suseong01.bite.domain.ranking.dto.RankingKeywordCountRow;
import com.suseong01.bite.domain.ranking.dto.RankingKeywordInsertRow;

/**
 * 트렌드 키워드 규칙. FUNC-RANKING-002 3-4 (AC-RANKING-002-05)
 */
class RankingKeywordCalculatorTest {

	private static final int SEOUL = 2;
	private static final int GANGNAM = 20;
	private static final int JONGNO = 21;

	private final RankingKeywordCalculator calculator = new RankingKeywordCalculator();

	private static RankingKeywordCountRow menu(int regionId, String normalized, String spelling, int count) {
		return new RankingKeywordCountRow(regionId, SEOUL, "MENU", normalized, spelling, null, count);
	}

	private static RankingKeywordCountRow theme(int regionId, int themeId, String name, int count) {
		return new RankingKeywordCountRow(regionId, SEOUL, "THEME", name, name, themeId, count);
	}

	private static List<RankingKeywordInsertRow> inRegion(List<RankingKeywordInsertRow> rows, int regionId) {
		return rows.stream().filter(r -> r.getRegionId() == regionId).toList();
	}

	@Test
	@DisplayName("AC-002-05: 리뷰 수 3 미만은 저장하지 않는다")
	void dropsKeywordsBelowThree() {
		List<RankingKeywordInsertRow> rows = calculator.calculate(
			List.of(menu(GANGNAM, "라멘", "라멘", 2), menu(GANGNAM, "파스타", "파스타", 3)), List.of());

		assertThat(inRegion(rows, GANGNAM)).extracting(RankingKeywordInsertRow::getKeyword).containsExactly("파스타");
	}

	@Test
	@DisplayName("지역별로 합산하고 상위 지역은 하위 지역의 리뷰 수를 더한다")
	void sumsAcrossLowerRegions() {
		List<RankingKeywordInsertRow> rows = calculator.calculate(
			List.of(menu(GANGNAM, "라멘", "라멘", 2), menu(JONGNO, "라멘", "라멘", 2)), List.of());

		assertThat(inRegion(rows, GANGNAM)).isEmpty();
		assertThat(inRegion(rows, JONGNO)).isEmpty();
		assertThat(inRegion(rows, SEOUL)).hasSize(1);
		assertThat(inRegion(rows, SEOUL).get(0).getReviewCount()).isEqualTo(4);
		assertThat(inRegion(rows, RankingRegions.NATIONAL)).hasSize(1);
	}

	@Test
	@DisplayName("정규화 전 표기 중 가장 많이 쓰인 것을 문구로 쓴다")
	void usesMostUsedSpelling() {
		List<RankingKeywordInsertRow> rows = calculator.calculate(List.of(
			menu(GANGNAM, "돈코츠라멘", "돈코츠 라멘", 1), menu(GANGNAM, "돈코츠라멘", "돈코츠라멘", 3),
			menu(JONGNO, "돈코츠라멘", "돈코츠라멘", 1)), List.of());

		List<RankingKeywordInsertRow> national = inRegion(rows, RankingRegions.NATIONAL);
		assertThat(national).hasSize(1);
		assertThat(national.get(0).getKeyword()).isEqualTo("돈코츠라멘");
		assertThat(national.get(0).getReviewCount()).isEqualTo(5);
		assertThat(national.get(0).getKeywordType()).isEqualTo("MENU");
		assertThat(national.get(0).getThemeId()).isNull();
	}

	@Test
	@DisplayName("리뷰 수가 같으면 THEME 이 먼저, 그다음 문구 오름차순이고 THEME 에는 theme_id 가 있다")
	void ordersThemeFirstOnTie() {
		List<RankingKeywordInsertRow> rows = calculator.calculate(
			List.of(menu(GANGNAM, "가지", "가지", 5), menu(GANGNAM, "나물", "나물", 5)),
			List.of(theme(GANGNAM, 7, "연말 모임", 5)));

		List<RankingKeywordInsertRow> gangnam = inRegion(rows, GANGNAM);
		assertThat(gangnam).extracting(RankingKeywordInsertRow::getKeyword).containsExactly("연말 모임", "가지", "나물");
		assertThat(gangnam).extracting(RankingKeywordInsertRow::getRankNo).containsExactly(1, 2, 3);
		assertThat(gangnam.get(0).getKeywordType()).isEqualTo("THEME");
		assertThat(gangnam.get(0).getThemeId()).isEqualTo(7);
	}

	@Test
	@DisplayName("지역마다 상위 10개만 저장한다")
	void keepsTop10PerRegion() {
		List<RankingKeywordCountRow> menus = new java.util.ArrayList<>();
		for (int i = 1; i <= 12; i++) {
			menus.add(menu(GANGNAM, "메뉴" + i, "메뉴" + i, 2 + i));
		}

		List<RankingKeywordInsertRow> gangnam = inRegion(calculator.calculate(menus, List.of()), GANGNAM);

		assertThat(gangnam).hasSize(10);
		assertThat(gangnam.get(0).getKeyword()).isEqualTo("메뉴12");
		assertThat(gangnam.get(9).getRankNo()).isEqualTo(10);
	}

	@Test
	@DisplayName("문구는 50자까지만 저장한다")
	void truncatesLongKeyword() {
		String longName = "가".repeat(60);

		List<RankingKeywordInsertRow> rows = calculator.calculate(List.of(menu(GANGNAM, longName, longName, 3)),
			List.of());

		assertThat(inRegion(rows, GANGNAM).get(0).getKeyword()).hasSize(50);
	}

	@Test
	@DisplayName("입력이 없으면 빈 목록이다")
	void emptyInput() {
		assertThat(calculator.calculate(List.of(), List.of())).isEmpty();
	}
}
