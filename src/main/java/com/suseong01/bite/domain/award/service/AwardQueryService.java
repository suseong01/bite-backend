package com.suseong01.bite.domain.award.service;

import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.award.dto.AwardGroupListResponse;
import com.suseong01.bite.domain.award.dto.AwardGroupRow;
import com.suseong01.bite.domain.award.dto.AwardSelectionResponse;
import com.suseong01.bite.domain.award.dto.AwardSelectionRow;
import com.suseong01.bite.domain.award.dto.AwardYearListResponse;
import com.suseong01.bite.domain.award.mapper.AwardMapper;
import com.suseong01.bite.domain.common.facade.CommonFacade;
import com.suseong01.bite.domain.store.dto.StoreCardResponse;
import com.suseong01.bite.domain.store.facade.StoreFacade;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalErrorCode;
import com.suseong01.bite.global.response.PageResponse;

import lombok.RequiredArgsConstructor;

/**
 * BITE 100 연도·카드·명단 조회. FUNC-AWARD-002, API-AWARD-001, API-AWARD-002, API-AWARD-003
 * 입력 위반은 모두 {@code INVALID_INPUT} 이다. 이력이 없는 연도·조합은 빈 목록이다.
 */
@Service
@RequiredArgsConstructor
public class AwardQueryService {

	private static final ZoneId KST = ZoneId.of("Asia/Seoul");
	private static final int DEFAULT_REGION_ID = 1;
	private static final int ALL_CATEGORY_ID = 0;
	private static final int DEFAULT_SIZE = 20;
	private static final int MAX_SIZE = 50;

	private final AwardMapper mapper;
	private final StoreFacade storeFacade;
	private final CommonFacade commonFacade;

	public AwardYearListResponse years() {
		return new AwardYearListResponse(mapper.findYears());
	}

	public AwardGroupListResponse groups(Integer year, Integer regionId, Integer categoryId) {
		int awardYear = validateYear(year);
		if (regionId != null) {
			validateRegion(regionId);
		}
		if (categoryId != null) {
			validateCategory(categoryId);
		}
		List<AwardGroupListResponse.Item> items = mapper.findGroups(awardYear, regionId, categoryId).stream()
			.map(this::toItem)
			.toList();
		return new AwardGroupListResponse(awardYear, items);
	}

	public PageResponse<AwardSelectionResponse> selections(Integer year, Integer regionId, Integer categoryId,
		Integer page, Integer size) {
		int awardYear = validateYear(year);
		int region = regionId == null ? DEFAULT_REGION_ID : regionId;
		int category = categoryId == null ? ALL_CATEGORY_ID : categoryId;
		int pageNumber = page == null ? 0 : page;
		int pageSize = size == null ? DEFAULT_SIZE : size;
		validateRegion(region);
		validateCategory(category);
		if (pageNumber < 0 || pageSize < 1 || pageSize > MAX_SIZE) {
			throw invalid();
		}

		List<AwardSelectionRow> rows = mapper.findSelections(awardYear, region, category, pageSize,
			(long) pageNumber * pageSize);
		Map<Long, StoreCardResponse> cards = storeFacade.findCards(rows.stream().map(AwardSelectionRow::getStoreId)
			.toList());
		// FK 가 있어 보통 없지만, 카드를 만들 수 없는 가게는 건너뛴다
		List<AwardSelectionResponse> items = rows.stream()
			.map(row -> toSelection(row, cards.get(row.getStoreId())))
			.filter(Objects::nonNull)
			.toList();
		return PageResponse.of(items, pageNumber, pageSize, mapper.countSelections(awardYear, region, category));
	}

	private AwardGroupListResponse.Item toItem(AwardGroupRow row) {
		return new AwardGroupListResponse.Item(
			new AwardGroupListResponse.Region(row.getRegionId(), row.getRegionName()),
			new AwardGroupListResponse.Category(row.getCategoryId(), row.getCategoryName()),
			row.getStoreCount());
	}

	private AwardSelectionResponse toSelection(AwardSelectionRow row, StoreCardResponse card) {
		if (card == null) {
			return null;
		}
		return new AwardSelectionResponse(row.getConsecutiveYears(),
			row.getSelectedAt().atZone(KST).toOffsetDateTime(), card);
	}

	private int validateYear(Integer year) {
		if (year == null || year < 1000 || year > 9999) {
			throw invalid();
		}
		return year;
	}

	private void validateRegion(int regionId) {
		if (!commonFacade.existsRegion(regionId)) {
			throw invalid();
		}
	}

	private void validateCategory(int categoryId) {
		if (categoryId != ALL_CATEGORY_ID && !commonFacade.isBaseCategory(categoryId)
			&& !commonFacade.isSpecialtyCategory(categoryId)) {
			throw invalid();
		}
	}

	private BusinessException invalid() {
		return new BusinessException(GlobalErrorCode.INVALID_INPUT);
	}
}
