package com.suseong01.bite.domain.store.service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.store.dto.StoreAwardBadgeRow;
import com.suseong01.bite.domain.store.dto.StoreBadgesResponse;
import com.suseong01.bite.domain.store.dto.StoreBite100BadgeRow;
import com.suseong01.bite.domain.store.dto.StoreRankingBadgeRow;
import com.suseong01.bite.domain.store.mapper.StoreListMapper;

import lombok.RequiredArgsConstructor;

/**
 * 가게의 배지(랭킹·BITE 100·외부 수상) 조립. 가게 목록 카드와 가게 상세가 같은 코드를 쓴다. FUNC-STORE-004, FUNC-STORE-008
 * 가게 수와 관계없이 쿼리 수가 고정이다(배지 종류별로 한 번씩, N+1 방지).
 */
@Service
@RequiredArgsConstructor
public class StoreBadgeService {

	private final StoreListMapper storeListMapper;

	/**
	 * 가게 ID마다 배지 묶음을 만든다. 배지가 없는 가게도 {@code ranking=null}, 빈 목록으로 채워 항상 값이 있다.
	 *
	 * @param storeIds 가게 ID 목록. 비어 있으면 쿼리 없이 빈 맵(빈 {@code IN ()} 은 SQL 오류)
	 */
	public Map<Long, StoreBadgesResponse> findBadges(List<Long> storeIds) {
		if (storeIds.isEmpty()) {
			return Map.of();
		}
		// 가게당 한 행으로 오지만 방어적으로 첫 값만 쓴다
		Map<Long, StoreBadgesResponse.Ranking> rankings = new HashMap<>();
		for (StoreRankingBadgeRow row : storeListMapper.findRankingBadges(storeIds)) {
			rankings.putIfAbsent(row.getStoreId(), new StoreBadgesResponse.Ranking(row.getRegionName(),
				row.getCategoryName(), row.getRankNo()));
		}
		Map<Long, List<StoreBadgesResponse.Bite100>> bite100s = storeListMapper.findBite100Badges(storeIds).stream()
			.collect(Collectors.groupingBy(StoreBite100BadgeRow::getStoreId,
				Collectors.mapping(this::toBite100, Collectors.toList())));
		Map<Long, List<StoreBadgesResponse.Award>> awards = storeListMapper.findAwards(storeIds).stream()
			.collect(Collectors.groupingBy(StoreAwardBadgeRow::getStoreId,
				Collectors.mapping(this::toAward, Collectors.toList())));

		Map<Long, StoreBadgesResponse> badges = new HashMap<>();
		for (Long storeId : storeIds) {
			badges.put(storeId, new StoreBadgesResponse(
				rankings.get(storeId),
				bite100s.getOrDefault(storeId, List.of()),
				awards.getOrDefault(storeId, List.of())));
		}
		return badges;
	}

	private StoreBadgesResponse.Bite100 toBite100(StoreBite100BadgeRow row) {
		return new StoreBadgesResponse.Bite100(row.getAwardYear(), row.getRegionName(), row.getCategoryName(),
			row.getConsecutiveYears());
	}

	private StoreBadgesResponse.Award toAward(StoreAwardBadgeRow row) {
		return new StoreBadgesResponse.Award(row.getAwardType(), row.getGrade(), row.getAwardYear());
	}
}
