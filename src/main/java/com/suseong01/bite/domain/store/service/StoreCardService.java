package com.suseong01.bite.domain.store.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.common.facade.CommonFacade;
import com.suseong01.bite.domain.common.facade.CommonStorageFacade;
import com.suseong01.bite.domain.store.dto.StoreBadgesResponse;
import com.suseong01.bite.domain.store.dto.StoreCardResponse;
import com.suseong01.bite.domain.store.dto.StoreCardRow;
import com.suseong01.bite.domain.store.dto.StoreImageSource;
import com.suseong01.bite.domain.store.dto.StoreThumbnailRow;
import com.suseong01.bite.domain.store.mapper.StoreListMapper;

import lombok.RequiredArgsConstructor;

/**
 * 가게 카드(storeCard) 조립. 가게 목록과 랭킹 등 storeCard 를 쓰는 곳이 같은 코드를 쓴다. FUNC-STORE-004, FUNC-RANKING-003
 * 카드 본문은 이미 읽은 행이나 가게 ID 목록으로 얻고, 썸네일·배지는 가게 ID 목록으로 쿼리 하나씩만 읽는다(N+1 방지).
 * 리뷰 사진이 없는 가게는 TourAPI 대표사진을 쓴다(FUNC-STORE-008).
 */
@Service
@RequiredArgsConstructor
public class StoreCardService {

	private final StoreListMapper storeListMapper;
	private final StoreBadgeService badgeService;
	private final CommonStorageFacade storageFacade;
	private final CommonFacade commonFacade;
	private final StoreImageLoader imageLoader;

	/** 읽어 둔 카드 행에 썸네일·배지를 붙인다. 입력 순서를 그대로 지킨다. 행이 없으면 쿼리 없이 빈 목록 */
	public List<StoreCardResponse> toCards(List<StoreCardRow> rows) {
		if (rows.isEmpty()) {
			// 빈 IN () 은 SQL 오류라 부가 정보 쿼리를 부르지 않는다
			return List.of();
		}
		List<Long> storeIds = rows.stream().map(StoreCardRow::getStoreId).toList();
		Map<Long, String> thumbnails = storeListMapper.findThumbnails(storeIds).stream()
			.collect(Collectors.toMap(StoreThumbnailRow::getStoreId, StoreThumbnailRow::getImageKey, (a, b) -> a));
		Map<Long, String> tourImages = findTourImages(storeIds, thumbnails);
		Map<Long, StoreBadgesResponse> badges = badgeService.findBadges(storeIds);
		return rows.stream()
			.map(row -> toCard(row, thumbnails, tourImages, badges.get(row.getStoreId())))
			.toList();
	}

	/**
	 * 가게 ID 목록의 카드. 폐업 가게도 거르지 않고 status 로 내려 보낸다(랭킹은 기준일 이후 폐업한 가게를 그대로 둔다).
	 * 없는 가게는 결과에 없다. 입력 순서와 상관없이 가게 ID 로 찾도록 맵으로 돌려준다.
	 *
	 * @param storeIds 가게 ID 목록. 비어 있으면 쿼리 없이 빈 맵
	 */
	public Map<Long, StoreCardResponse> findCards(List<Long> storeIds) {
		if (storeIds.isEmpty()) {
			return Map.of();
		}
		List<StoreCardResponse> cards = toCards(storeListMapper.findCardsByIds(storeIds));
		Map<Long, StoreCardResponse> byId = new LinkedHashMap<>();
		cards.forEach(card -> byId.put(card.storeId(), card));
		return byId;
	}

	/**
	 * 가게별 최신 공개 사진 URL 최대 limit 장. 사진이 없는 가게는 결과에 없다. FUNC-RANKING-003
	 *
	 * @param storeIds 가게 ID 목록. 비어 있으면 쿼리 없이 빈 맵
	 */
	public Map<Long, List<String>> findPhotoUrls(List<Long> storeIds, int limit) {
		if (storeIds.isEmpty()) {
			return Map.of();
		}
		return storeListMapper.findPhotoKeys(storeIds, limit).stream()
			.collect(Collectors.groupingBy(StoreThumbnailRow::getStoreId,
				Collectors.mapping(row -> storageFacade.toUrl(row.getImageKey()), Collectors.toList())));
	}

	/** 리뷰 사진이 없는 가게의 TourAPI 사진. 전부 리뷰 사진이 있으면 쿼리하지 않는다 */
	private Map<Long, String> findTourImages(List<Long> storeIds, Map<Long, String> thumbnails) {
		List<Long> withoutPhoto = storeIds.stream().filter(id -> !thumbnails.containsKey(id)).toList();
		return withoutPhoto.isEmpty() ? Map.of()
			: imageLoader.load(storeListMapper.findImageTargets(withoutPhoto));
	}

	private StoreCardResponse toCard(StoreCardRow row, Map<Long, String> thumbnails, Map<Long, String> tourImages,
		StoreBadgesResponse badges) {
		String thumbnailKey = thumbnails.get(row.getStoreId());
		String thumbnailUrl = thumbnailKey == null ? tourImages.get(row.getStoreId())
			: storageFacade.toUrl(thumbnailKey);
		StoreImageSource thumbnailSource = thumbnailUrl == null ? null
			: thumbnailKey == null ? StoreImageSource.TOUR_API : StoreImageSource.REVIEW;
		return new StoreCardResponse(
			row.getStoreId(),
			row.getName(),
			row.getCategoryName(),
			row.getSpecialtyName(),
			row.getRegionName(),
			commonFacade.findAreaName(row.getJibunAddress(), row.getRoadAddress()),
			row.getRoadAddress(),
			thumbnailUrl,
			thumbnailSource,
			row.getWeightedScore(),
			row.getReviewCount(),
			row.getStatus(),
			badges);
	}
}
