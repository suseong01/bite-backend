package com.suseong01.bite.domain.ranking.service;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.common.facade.CommonFacade;
import com.suseong01.bite.domain.ranking.dto.RankingAreaCandidateRow;
import com.suseong01.bite.domain.ranking.dto.RankingAreaListResponse;
import com.suseong01.bite.domain.ranking.mapper.RankingMapper;

import lombok.RequiredArgsConstructor;

/**
 * 동네(areaName) 단위 랭킹 후보. FUNC-RANKING-003, FUNC-COMMON-004
 * 동네 이름은 저장하지 않으므로 배치 순위를 읽지 않고, 요청 시점에 후보를 읽어 주소에서 동네를 계산해 거른다.
 */
@Service
@RequiredArgsConstructor
public class RankingAreaService {

	private final RankingListValidator validator;
	private final RankingMapper mapper;
	private final RankingProperties props;
	private final CommonFacade commonFacade;

	/** 시도 안에서 후보 가게가 있는 동네. 가게 수 내림차순 → 이름 → 시군구 ID. API-RANKING-003 */
	public RankingAreaListResponse findAreas(Integer regionId, Integer categoryId) {
		int category = validator.validateAreaList(regionId, categoryId);
		Map<AreaKey, Integer> counts = new LinkedHashMap<>();
		for (RankingAreaCandidateRow row : findCandidates(regionId, category)) {
			String areaName = findAreaName(row);
			if (areaName != null) {
				counts.merge(new AreaKey(row.getRegionId(), areaName), 1, Integer::sum);
			}
		}
		List<RankingAreaListResponse.Item> items = counts.entrySet().stream()
			.map(e -> new RankingAreaListResponse.Item(e.getKey().regionId(), e.getKey().areaName(), e.getValue()))
			.sorted(Comparator.comparingInt(RankingAreaListResponse.Item::storeCount).reversed()
				.thenComparing(RankingAreaListResponse.Item::areaName)
				.thenComparingInt(RankingAreaListResponse.Item::regionId))
			.toList();
		return new RankingAreaListResponse(items);
	}

	/** 시군구 안 그 동네의 후보 가게 ID를 순위대로 limit 개까지. 입력은 호출하는 쪽이 검증한다 */
	List<Long> findStoreIds(int regionId, String areaName, int categoryId, int limit) {
		return findCandidates(regionId, categoryId).stream()
			.filter(row -> areaName.equals(findAreaName(row)))
			.limit(limit)
			.map(RankingAreaCandidateRow::getStoreId)
			.toList();
	}

	private List<RankingAreaCandidateRow> findCandidates(int regionId, int categoryId) {
		return mapper.findAreaCandidates(regionId, categoryId, props.minReviewCount(), props.minReviewerCount());
	}

	private String findAreaName(RankingAreaCandidateRow row) {
		return commonFacade.findAreaName(row.getJibunAddress(), row.getRoadAddress());
	}

	private record AreaKey(int regionId, String areaName) {
	}
}
