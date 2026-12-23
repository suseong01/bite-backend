package com.suseong01.bite.domain.ranking.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.ranking.dto.RankingListCondition;
import com.suseong01.bite.domain.ranking.dto.RankingListResponse;
import com.suseong01.bite.domain.ranking.dto.RankingRankRow;
import com.suseong01.bite.domain.ranking.dto.RankingStoreResponse;
import com.suseong01.bite.domain.ranking.mapper.RankingMapper;
import com.suseong01.bite.domain.store.dto.StoreCardResponse;
import com.suseong01.bite.domain.store.facade.StoreFacade;

import lombok.RequiredArgsConstructor;

/**
 * 실시간 랭킹 조회. FUNC-RANKING-003
 * 배치가 저장한 가장 최근 기준일의 순위를 읽기만 한다(요청 시점 계산 없음). 오늘 배치가 실패했으면 직전 기준일이 최신이라
 * 어제 결과가 나온다. 순위 변동은 직전 기준일의 같은 지역·카테고리 Top100 과 비교한다(limit 과 상관없이 100위까지 읽어
 * Top10 조회에서 11~100위였던 가게가 신규로 잘못 표시되지 않게 한다). 쿼리 수는 가게 수와 관계없이 고정이다.
 * 동네(areaName) 랭킹만 예외로 요청 시점의 후보를 {@link RankingAreaService} 에서 받고 순위 변동을 주지 않는다.
 */
@Service
@RequiredArgsConstructor
public class RankingListService {

	private static final ZoneId KST = ZoneId.of("Asia/Seoul");
	/** 저장된 순위의 끝. 순위 변동 비교는 limit 과 상관없이 여기까지 읽는다 */
	private static final int COMPARE_LIMIT = RankingListValidator.MAX_LIMIT;

	/** 랭킹 항목 하나에 담는 사진 수 */
	private static final int PHOTO_LIMIT = 5;

	private final RankingListValidator validator;
	private final RankingMapper mapper;
	private final StoreFacade storeFacade;
	private final RankingAreaService areaService;

	public RankingListResponse list(Integer regionId, Integer categoryId, Integer limit) {
		RankingListCondition condition = validator.validate(regionId, categoryId, limit);
		RankingListResponse.Region region = new RankingListResponse.Region(condition.regionId(),
			condition.regionName());
		RankingListResponse.Category category = new RankingListResponse.Category(condition.categoryId(),
			condition.categoryName());

		LocalDate rankingDate = mapper.findLatestRankingDate();
		if (rankingDate == null) {
			// 랭킹 배치가 한 번도 성공하지 않았다
			return new RankingListResponse(null, null, region, category, List.of());
		}
		OffsetDateTime calculatedAt = toOffset(mapper.findRankingFinishedAt(rankingDate));

		List<RankingRankRow> rows = mapper.findRankings(rankingDate, condition.regionId(), condition.categoryId(),
			condition.limit());
		if (rows.isEmpty()) {
			return new RankingListResponse(rankingDate, calculatedAt, region, category, List.of());
		}

		Map<Long, Integer> previousRanks = findPreviousRanks(rankingDate, condition);
		Map<Long, StoreCardResponse> cards = storeFacade.findCards(rows.stream().map(RankingRankRow::getStoreId)
			.toList());
		Map<Long, List<String>> photos = findPhotos(cards);

		List<RankingListResponse.Item> items = new ArrayList<>();
		for (RankingRankRow row : rows) {
			StoreCardResponse card = cards.get(row.getStoreId());
			if (card == null) {
				// FK 가 있어 보통 없지만, 카드를 만들 수 없는 가게는 순위에서 건너뛴다
				continue;
			}
			items.add(toItem(row, toStore(card, photos), previousRanks));
		}
		return new RankingListResponse(rankingDate, calculatedAt, region, category, items);
	}

	/** 동네 랭킹. 기준일·계산 시각은 최신 배치 값이고, 첫 배치 전이면 전체 랭킹처럼 빈 목록이다 */
	public RankingListResponse listByArea(Integer regionId, String areaName, Integer categoryId, Integer limit) {
		RankingListCondition condition = validator.validateArea(regionId, areaName, categoryId, limit);
		RankingListResponse.Region region = new RankingListResponse.Region(condition.regionId(),
			condition.regionName());
		RankingListResponse.Category category = new RankingListResponse.Category(condition.categoryId(),
			condition.categoryName());

		LocalDate rankingDate = mapper.findLatestRankingDate();
		if (rankingDate == null) {
			return new RankingListResponse(null, null, region, category, List.of());
		}
		OffsetDateTime calculatedAt = toOffset(mapper.findRankingFinishedAt(rankingDate));

		List<Long> storeIds = areaService.findStoreIds(condition.regionId(), areaName, condition.categoryId(),
			condition.limit());
		Map<Long, StoreCardResponse> cards = storeFacade.findCards(storeIds);
		Map<Long, List<String>> photos = findPhotos(cards);
		List<RankingListResponse.Item> items = new ArrayList<>();
		for (Long storeId : storeIds) {
			StoreCardResponse card = cards.get(storeId);
			if (card != null) {
				items.add(new RankingListResponse.Item(items.size() + 1, null, false, toStore(card, photos)));
			}
		}
		return new RankingListResponse(rankingDate, calculatedAt, region, category, items);
	}

	private Map<Long, List<String>> findPhotos(Map<Long, StoreCardResponse> cards) {
		return storeFacade.findPhotoUrls(List.copyOf(cards.keySet()), PHOTO_LIMIT);
	}

	private RankingStoreResponse toStore(StoreCardResponse card, Map<Long, List<String>> photos) {
		// 리뷰 사진이 없으면 카드의 대표사진(TourAPI) 한 장을 쓴다
		List<String> fallback = card.thumbnailUrl() == null ? List.of() : List.of(card.thumbnailUrl());
		return new RankingStoreResponse(card, photos.getOrDefault(card.storeId(), fallback));
	}

	/** 직전 기준일의 가게별 순위. 직전 기준일 자체가 없으면 null(모두 변동 없음으로 표시) */
	private Map<Long, Integer> findPreviousRanks(LocalDate rankingDate, RankingListCondition condition) {
		LocalDate previousDate = mapper.findPreviousRankingDate(rankingDate);
		if (previousDate == null) {
			return null;
		}
		Map<Long, Integer> ranks = new HashMap<>();
		for (RankingRankRow row : mapper.findRankings(previousDate, condition.regionId(), condition.categoryId(),
			COMPARE_LIMIT)) {
			ranks.putIfAbsent(row.getStoreId(), row.getRankNo());
		}
		return ranks;
	}

	private RankingListResponse.Item toItem(RankingRankRow row, RankingStoreResponse store,
		Map<Long, Integer> previousRanks) {
		if (previousRanks == null) {
			return new RankingListResponse.Item(row.getRankNo(), null, false, store);
		}
		Integer previous = previousRanks.get(row.getStoreId());
		if (previous == null) {
			return new RankingListResponse.Item(row.getRankNo(), null, true, store);
		}
		return new RankingListResponse.Item(row.getRankNo(), previous - row.getRankNo(), false, store);
	}

	private OffsetDateTime toOffset(LocalDateTime finishedAt) {
		return finishedAt == null ? null : finishedAt.atZone(KST).toOffsetDateTime();
	}
}
