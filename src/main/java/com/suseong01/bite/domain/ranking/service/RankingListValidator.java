package com.suseong01.bite.domain.ranking.service;

import java.util.Set;

import org.springframework.stereotype.Component;

import com.suseong01.bite.domain.ranking.dto.RankingListCondition;
import com.suseong01.bite.domain.ranking.dto.RankingListResponse;
import com.suseong01.bite.domain.ranking.dto.RankingRegionRow;
import com.suseong01.bite.domain.ranking.mapper.RankingMapper;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalErrorCode;

import lombok.RequiredArgsConstructor;

/**
 * 랭킹 조회 입력 검증. FUNC-RANKING-003, API-RANKING-001
 * limit 은 10·100 만, regionId 는 region 에 있어야 하고 categoryId 는 0(전체)이거나 category 에 있어야 한다.
 * 위반은 모두 {@code INVALID_INPUT} 이다(지역·카테고리 전용 NOT_FOUND 코드는 없다).
 */
@Component
@RequiredArgsConstructor
public class RankingListValidator {

	static final int DEFAULT_REGION_ID = 1;
	static final int ALL_CATEGORY_ID = 0;
	static final int DEFAULT_LIMIT = 10;
	static final int MAX_LIMIT = 100;
	private static final String ALL_CATEGORY_NAME = "전체";

	/** 동네 조회를 제공하는 시도(region.name) */
	private static final Set<String> AREA_SIDOS = Set.of("서울특별시", "부산광역시", "대구광역시", "대전광역시");

	private final RankingMapper mapper;

	/** 트렌드 조회의 지역. 안 주면 전국이고 없는 지역이면 {@code INVALID_INPUT} */
	public RankingListResponse.Region validateRegion(Integer regionId) {
		int region = regionId == null ? DEFAULT_REGION_ID : regionId;
		String name = mapper.findRegionName(region);
		if (name == null) {
			throw invalid();
		}
		return new RankingListResponse.Region(region, name);
	}

	public RankingListCondition validate(Integer regionId, Integer categoryId, Integer limit) {
		int region = regionId == null ? DEFAULT_REGION_ID : regionId;
		int category = categoryId == null ? ALL_CATEGORY_ID : categoryId;
		int size = limit == null ? DEFAULT_LIMIT : limit;
		if (size != DEFAULT_LIMIT && size != MAX_LIMIT) {
			throw invalid();
		}
		String regionName = mapper.findRegionName(region);
		if (regionName == null) {
			throw invalid();
		}
		String categoryName = ALL_CATEGORY_NAME;
		if (category != ALL_CATEGORY_ID) {
			categoryName = mapper.findCategoryName(category);
			if (categoryName == null) {
				throw invalid();
			}
		}
		return new RankingListCondition(region, regionName, category, categoryName, size);
	}

	/** 동네 랭킹: 기본 검증에 더해 regionId 는 대상 시도의 시군구여야 하고 areaName 은 비어 있으면 안 된다 */
	public RankingListCondition validateArea(Integer regionId, String areaName, Integer categoryId, Integer limit) {
		RankingListCondition condition = validate(regionId, categoryId, limit);
		if (areaName.isBlank()) {
			throw invalid();
		}
		requireAreaRegion(condition.regionId(), "SIGUNGU");
		return condition;
	}

	/**
	 * 동네 목록: regionId 는 필수이고 대상 시도여야 한다.
	 *
	 * @return 검증한 categoryId(안 주면 0)
	 */
	public int validateAreaList(Integer regionId, Integer categoryId) {
		if (regionId == null) {
			throw invalid();
		}
		requireAreaRegion(regionId, "SIDO");
		return validate(regionId, categoryId, null).categoryId();
	}

	private void requireAreaRegion(int regionId, String level) {
		RankingRegionRow region = mapper.findRegion(regionId);
		if (region == null || !level.equals(region.getLevel()) || !AREA_SIDOS.contains(region.getSidoName())) {
			throw invalid();
		}
	}

	private BusinessException invalid() {
		return new BusinessException(GlobalErrorCode.INVALID_INPUT);
	}
}
