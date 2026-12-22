package com.suseong01.bite.domain.ranking.service;

import org.springframework.stereotype.Component;

import com.suseong01.bite.domain.ranking.dto.RankingListCondition;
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

	private final RankingMapper mapper;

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

	private BusinessException invalid() {
		return new BusinessException(GlobalErrorCode.INVALID_INPUT);
	}
}
