package com.suseong01.bite.domain.store.service;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.common.facade.CommonStorageFacade;
import com.suseong01.bite.domain.store.dto.StoreAwardBadgeRow;
import com.suseong01.bite.domain.store.dto.StoreBadgesResponse;
import com.suseong01.bite.domain.store.dto.StoreBite100BadgeRow;
import com.suseong01.bite.domain.store.dto.StoreCardResponse;
import com.suseong01.bite.domain.store.dto.StoreCardRow;
import com.suseong01.bite.domain.store.dto.StoreListCondition;
import com.suseong01.bite.domain.store.dto.StoreRankingBadgeRow;
import com.suseong01.bite.domain.store.dto.StoreThumbnailRow;
import com.suseong01.bite.domain.store.mapper.StoreListMapper;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.response.PageResponse;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * 가게 목록. 입력 검증 → 한 페이지 조회 → 썸네일·배지를 한 번씩 조회해 붙이기 → 최근 검색어 저장. FUNC-STORE-004
 * 가게 수와 관계없이 쿼리 수가 고정이다(N+1 방지). 비회원도 쓰며, 로그인했을 때만 최근 검색어를 저장한다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StoreListService {

	private final StoreListValidator validator;
	private final StoreListMapper storeListMapper;
	private final StoreSearchHistoryWriter searchHistoryWriter;
	private final CommonStorageFacade storageFacade;

	/**
	 * @param memberId 로그인 회원 ID. 비회원이면 null
	 * @throws BusinessException 입력 오류는 {@code INVALID_INPUT}, 정렬 오류는 {@code INVALID_SORT}
	 */
	public PageResponse<StoreCardResponse> list(Long memberId, Integer regionId, Integer categoryId,
		Integer specialtyId, BigDecimal ratingMin, BigDecimal ratingMax, Integer minReviews, String keyword,
		String award, String sort, Integer page, Integer size) {
		StoreListCondition condition = validator.validate(regionId, categoryId, specialtyId, ratingMin, ratingMax,
			minReviews, keyword, award, sort, page, size);

		List<StoreCardRow> rows = storeListMapper.findPage(condition);
		long totalCount = storeListMapper.count(condition);
		saveRecentKeyword(memberId, condition);
		if (rows.isEmpty()) {
			// 빈 IN () 은 SQL 오류라 부가 정보 쿼리를 부르지 않는다
			return PageResponse.of(List.of(), condition.page(), condition.size(), totalCount);
		}

		List<Long> storeIds = rows.stream().map(StoreCardRow::getStoreId).toList();
		Map<Long, String> thumbnails = storeListMapper.findThumbnails(storeIds).stream()
			.collect(Collectors.toMap(StoreThumbnailRow::getStoreId, StoreThumbnailRow::getImageKey, (a, b) -> a));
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

		List<StoreCardResponse> items = rows.stream()
			.map(row -> toCard(row, thumbnails, rankings, bite100s, awards))
			.toList();
		return PageResponse.of(items, condition.page(), condition.size(), totalCount);
	}

	/**
	 * 로그인 + keyword + 첫 페이지일 때만 저장한다(다음 페이지 조회로 중복 저장하지 않는다).
	 * 저장에 실패해도 목록 응답은 성공이어야 하므로 예외를 삼키고 로그만 남긴다. 검색어·회원 정보는 로그에 남기지 않는다.
	 */
	private void saveRecentKeyword(Long memberId, StoreListCondition condition) {
		if (memberId == null || condition.keyword() == null || condition.page() != 0) {
			return;
		}
		try {
			searchHistoryWriter.save(memberId, condition.keyword());
		} catch (RuntimeException e) {
			log.warn("최근 검색어 저장에 실패했습니다. ({})", e.getClass().getSimpleName());
		}
	}

	private StoreCardResponse toCard(StoreCardRow row, Map<Long, String> thumbnails,
		Map<Long, StoreBadgesResponse.Ranking> rankings, Map<Long, List<StoreBadgesResponse.Bite100>> bite100s,
		Map<Long, List<StoreBadgesResponse.Award>> awards) {
		String thumbnailKey = thumbnails.get(row.getStoreId());
		StoreBadgesResponse badges = new StoreBadgesResponse(
			rankings.get(row.getStoreId()),
			bite100s.getOrDefault(row.getStoreId(), List.of()),
			awards.getOrDefault(row.getStoreId(), List.of()));
		return new StoreCardResponse(
			row.getStoreId(),
			row.getName(),
			row.getCategoryName(),
			row.getSpecialtyName(),
			row.getRegionName(),
			row.getRoadAddress(),
			thumbnailKey == null ? null : storageFacade.toUrl(thumbnailKey),
			row.getWeightedScore(),
			row.getRawAvg(),
			row.getReviewCount(),
			row.getStatus(),
			badges);
	}

	private StoreBadgesResponse.Bite100 toBite100(StoreBite100BadgeRow row) {
		return new StoreBadgesResponse.Bite100(row.getAwardYear(), row.getRegionName(), row.getCategoryName(),
			row.getConsecutiveYears());
	}

	private StoreBadgesResponse.Award toAward(StoreAwardBadgeRow row) {
		return new StoreBadgesResponse.Award(row.getAwardType(), row.getGrade(), row.getAwardYear());
	}
}
