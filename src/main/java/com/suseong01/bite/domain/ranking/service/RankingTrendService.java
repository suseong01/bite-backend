package com.suseong01.bite.domain.ranking.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.ranking.dto.RankingListResponse;
import com.suseong01.bite.domain.ranking.dto.RankingTrendRankRow;
import com.suseong01.bite.domain.ranking.dto.RankingTrendResponse;
import com.suseong01.bite.domain.ranking.mapper.RankingMapper;
import com.suseong01.bite.domain.store.dto.StoreCardResponse;
import com.suseong01.bite.domain.store.facade.StoreFacade;

import lombok.RequiredArgsConstructor;

/**
 * 현재 트렌드 조회. FUNC-RANKING-010
 * 랭킹 배치가 저장한 가장 최근 기준일의 TREND 순위와 키워드를 읽기만 한다. 순위 변동은 직전 기준일과 비교한다.
 */
@Service
@RequiredArgsConstructor
public class RankingTrendService {

	private final RankingListValidator validator;
	private final RankingMapper mapper;
	private final StoreFacade storeFacade;

	public RankingTrendResponse trend(Integer regionId) {
		RankingListResponse.Region region = validator.validateRegion(regionId);
		LocalDate date = mapper.findLatestTrendDate();
		if (date == null) {
			return new RankingTrendResponse(null, region, List.of(), List.of());
		}
		List<RankingTrendResponse.Keyword> keywords = mapper.findTrendKeywords(date, region.regionId()).stream()
			.map(row -> new RankingTrendResponse.Keyword(row.getRankNo(), row.getKeywordType(), row.getKeyword(),
				row.getThemeId(), row.getReviewCount()))
			.toList();
		return new RankingTrendResponse(date, region, findItems(date, region.regionId()), keywords);
	}

	private List<RankingTrendResponse.Item> findItems(LocalDate date, int regionId) {
		List<RankingTrendRankRow> rows = mapper.findTrendRankings(date, regionId);
		if (rows.isEmpty()) {
			return List.of();
		}
		LocalDate previousDate = mapper.findPreviousTrendDate(date);
		Map<Long, Integer> previousRanks = previousDate == null ? null
			: mapper.findTrendRankings(previousDate, regionId).stream()
				.collect(Collectors.toMap(RankingTrendRankRow::getStoreId, RankingTrendRankRow::getRankNo));
		Map<Long, StoreCardResponse> cards = storeFacade.findCards(rows.stream().map(RankingTrendRankRow::getStoreId)
			.toList());

		List<RankingTrendResponse.Item> items = new ArrayList<>();
		for (RankingTrendRankRow row : rows) {
			StoreCardResponse card = cards.get(row.getStoreId());
			if (card == null) {
				continue;
			}
			Integer previous = previousRanks == null ? null : previousRanks.get(row.getStoreId());
			items.add(new RankingTrendResponse.Item(row.getRankNo(),
				previous == null ? null : previous - row.getRankNo(), previousRanks != null && previous == null,
				row.getNewReviewCount(), card));
		}
		return items;
	}
}
