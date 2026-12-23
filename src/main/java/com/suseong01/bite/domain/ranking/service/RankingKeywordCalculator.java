package com.suseong01.bite.domain.ranking.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.springframework.stereotype.Component;

import com.suseong01.bite.domain.ranking.dto.RankingKeywordCountRow;
import com.suseong01.bite.domain.ranking.dto.RankingKeywordInsertRow;

/**
 * 메뉴·테마 리뷰 수를 지역별로 합쳐 트렌드 키워드 상위 10개를 정한다. FUNC-RANKING-002 3-4
 * 리뷰 수 3 이상만 후보이고, 같으면 THEME 이 먼저, 그다음은 문구 오름차순이다.
 * MENU 문구는 정규화 전 표기 중 가장 많이 쓰인 것이다. 동의어 묶기는 하지 않는다.
 * 한 리뷰에 같은 메뉴의 다른 표기가 함께 붙으면 표기별로 세어 리뷰 수가 조금 많아질 수 있다(드문 경우).
 */
@Component
public class RankingKeywordCalculator {

	static final int MIN_REVIEW_COUNT = 3;
	static final int KEYWORD_LIMIT = 10;
	/** trend_keyword.keyword 길이 */
	static final int KEYWORD_MAX_LENGTH = 50;
	private static final String THEME = "THEME";

	private static final Comparator<Keyword> ORDER = Comparator.comparing(Keyword::reviewCount,
		Comparator.reverseOrder())
		.thenComparing(k -> THEME.equals(k.type()) ? 0 : 1)
		.thenComparing(Keyword::text);

	public List<RankingKeywordInsertRow> calculate(List<RankingKeywordCountRow> menus,
		List<RankingKeywordCountRow> themes) {
		Map<Integer, Map<String, Accumulator>> byRegion = new TreeMap<>();
		accumulate(byRegion, menus);
		accumulate(byRegion, themes);

		List<RankingKeywordInsertRow> rows = new ArrayList<>();
		byRegion.forEach((regionId, accumulators) -> {
			List<Keyword> keywords = new ArrayList<>();
			for (Accumulator a : accumulators.values()) {
				if (a.total >= MIN_REVIEW_COUNT) {
					keywords.add(a.toKeyword());
				}
			}
			keywords.sort(ORDER);
			for (int i = 0; i < Math.min(KEYWORD_LIMIT, keywords.size()); i++) {
				Keyword k = keywords.get(i);
				rows.add(new RankingKeywordInsertRow(regionId, i + 1, k.type(), k.text(), k.themeId(),
					k.reviewCount()));
			}
		});
		return rows;
	}

	private void accumulate(Map<Integer, Map<String, Accumulator>> byRegion, List<RankingKeywordCountRow> source) {
		for (RankingKeywordCountRow row : source) {
			String key = row.getKeywordType() + ":" + row.getNormalized();
			for (int regionId : RankingRegions.scopesOf(row.getRegionId(), row.getSidoId())) {
				Accumulator a = byRegion.computeIfAbsent(regionId, k -> new HashMap<>())
					.computeIfAbsent(key, k -> new Accumulator(row.getKeywordType(), row.getThemeId()));
				a.add(row.getKeyword(), row.getReviewCount());
			}
		}
	}

	private record Keyword(String type, String text, Integer themeId, int reviewCount) {

	}

	/** 한 지역의 키워드 하나. 표기별 리뷰 수를 모아 합계와 대표 표기를 정한다 */
	private static final class Accumulator {

		private final String type;
		private final Integer themeId;
		private final Map<String, Integer> spellings = new HashMap<>();
		private int total;

		Accumulator(String type, Integer themeId) {
			this.type = type;
			this.themeId = themeId;
		}

		void add(String spelling, int count) {
			spellings.merge(spelling, count, Integer::sum);
			total += count;
		}

		Keyword toKeyword() {
			String best = spellings.entrySet().stream()
				.sorted(Map.Entry.<String, Integer>comparingByValue(Comparator.reverseOrder())
					.thenComparing(Map.Entry.comparingByKey()))
				.map(Map.Entry::getKey).findFirst().orElse("");
			String text = best.length() <= KEYWORD_MAX_LENGTH ? best : best.substring(0, KEYWORD_MAX_LENGTH);
			return new Keyword(type, text, themeId, total);
		}
	}
}
