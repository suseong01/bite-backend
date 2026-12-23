package com.suseong01.bite.domain.ranking.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.TreeMap;

import org.springframework.stereotype.Component;

import com.suseong01.bite.domain.ranking.dto.RankingCandidateRow;
import com.suseong01.bite.domain.ranking.dto.RankingInsertRow;
import com.suseong01.bite.domain.ranking.dto.RankingTrendStoreRow;
import com.suseong01.bite.domain.ranking.dto.RankingType;

/**
 * 후보와 새 리뷰 수로 지역 × 카테고리 랭킹(REALTIME Top100)과 지역별 트렌드(TREND Top10)를 정한다.
 * FUNC-RANKING-002 3-2, 3-3. DB 를 쓰지 않는 계산이라 단위 테스트로 규칙을 확인한다.
 */
@Component
public class RankingCalculator {

	static final int REALTIME_LIMIT = 100;
	static final int TREND_LIMIT = 10;
	/** category_id = 0 은 "전체" */
	static final int ALL_CATEGORY = 0;

	/** 가중 평점 DESC → 리뷰 수 DESC → 가게 ID DESC */
	private static final Comparator<RankingCandidateRow> REALTIME_ORDER = Comparator
		.comparing(RankingCandidateRow::getWeightedScore, Comparator.reverseOrder())
		.thenComparing(RankingCandidateRow::getReviewCount, Comparator.reverseOrder())
		.thenComparing(RankingCandidateRow::getStoreId, Comparator.reverseOrder());

	/** 새 리뷰 수 DESC → 가중 평점 DESC(없으면 맨 뒤) → 가게 ID DESC */
	private static final Comparator<RankingTrendStoreRow> TREND_ORDER = Comparator
		.comparing(RankingTrendStoreRow::getNewReviewCount, Comparator.reverseOrder())
		.thenComparing(RankingTrendStoreRow::getWeightedScore,
			Comparator.nullsLast(Comparator.<BigDecimal>reverseOrder()))
		.thenComparing(RankingTrendStoreRow::getStoreId, Comparator.reverseOrder());

	/** 각 (지역, 카테고리) 조합의 상위 100개. 후보가 없는 조합은 행을 만들지 않는다 */
	public List<RankingInsertRow> realtime(List<RankingCandidateRow> candidates) {
		Map<ScopeKey, PriorityQueue<RankingCandidateRow>> tops = new TreeMap<>();
		for (RankingCandidateRow c : candidates) {
			Set<Integer> regions = RankingRegions.scopesOf(c.getRegionId(), c.getSidoId());
			for (int regionId : regions) {
				offer(tops, new ScopeKey(regionId, ALL_CATEGORY), c);
				offer(tops, new ScopeKey(regionId, c.getCategoryId()), c);
				if (c.getSpecialtyCategoryId() != null) {
					offer(tops, new ScopeKey(regionId, c.getSpecialtyCategoryId()), c);
				}
			}
		}
		List<RankingInsertRow> rows = new ArrayList<>();
		tops.forEach((key, queue) -> {
			List<RankingCandidateRow> sorted = new ArrayList<>(queue);
			sorted.sort(REALTIME_ORDER);
			for (int i = 0; i < sorted.size(); i++) {
				RankingCandidateRow c = sorted.get(i);
				rows.add(new RankingInsertRow(RankingType.REALTIME, key.regionId(), key.categoryId(), i + 1,
					c.getStoreId(), c.getWeightedScore(), c.getReviewCount()));
			}
		});
		return rows;
	}

	/** 지역별 상위 10개. 카테고리는 나누지 않는다(category_id = 0). 새 리뷰가 없는 지역은 행이 없다 */
	public List<RankingInsertRow> trend(List<RankingTrendStoreRow> stores) {
		Map<Integer, PriorityQueue<RankingTrendStoreRow>> tops = new TreeMap<>();
		Comparator<RankingTrendStoreRow> worstFirst = TREND_ORDER.reversed();
		for (RankingTrendStoreRow s : stores) {
			for (int regionId : RankingRegions.scopesOf(s.getRegionId(), s.getSidoId())) {
				PriorityQueue<RankingTrendStoreRow> queue = tops.computeIfAbsent(regionId,
					k -> new PriorityQueue<>(worstFirst));
				queue.add(s);
				if (queue.size() > TREND_LIMIT) {
					queue.poll();
				}
			}
		}
		List<RankingInsertRow> rows = new ArrayList<>();
		tops.forEach((regionId, queue) -> {
			List<RankingTrendStoreRow> sorted = new ArrayList<>(queue);
			sorted.sort(TREND_ORDER);
			for (int i = 0; i < sorted.size(); i++) {
				RankingTrendStoreRow s = sorted.get(i);
				rows.add(new RankingInsertRow(RankingType.TREND, regionId, ALL_CATEGORY, i + 1, s.getStoreId(),
					s.getWeightedScore(), s.getNewReviewCount()));
			}
		});
		return rows;
	}

	/** 조합마다 상위 N개만 들고 있도록, 가장 낮은 것이 앞에 오는 큐에 넣고 넘치면 뺀다 */
	private void offer(Map<ScopeKey, PriorityQueue<RankingCandidateRow>> tops, ScopeKey key, RankingCandidateRow c) {
		PriorityQueue<RankingCandidateRow> queue = tops.computeIfAbsent(key,
			k -> new PriorityQueue<>(REALTIME_ORDER.reversed()));
		queue.add(c);
		if (queue.size() > REALTIME_LIMIT) {
			queue.poll();
		}
	}

	/** 랭킹 한 조합. 지역 → 카테고리 순으로 정렬된다 */
	private record ScopeKey(int regionId, int categoryId) implements Comparable<ScopeKey> {

		@Override
		public int compareTo(ScopeKey o) {
			int byRegion = Integer.compare(regionId, o.regionId);
			return byRegion != 0 ? byRegion : Integer.compare(categoryId, o.categoryId);
		}
	}
}
