package com.suseong01.bite.domain.store;

import java.util.List;

import com.suseong01.bite.domain.common.CommonTestFixtures;
import com.suseong01.bite.domain.common.dto.CommonCategoryRow;
import com.suseong01.bite.domain.common.facade.CommonFacade;
import com.suseong01.bite.domain.common.service.AreaNameService;
import com.suseong01.bite.domain.common.service.CategoryMappingService;
import com.suseong01.bite.domain.common.service.CategoryService;
import com.suseong01.bite.domain.common.service.RegionMappingService;
import com.suseong01.bite.domain.common.service.RegionService;
import com.suseong01.bite.domain.common.service.SpecialtyClassificationService;
import com.suseong01.bite.domain.store.dto.StoreSyncRow;
import com.suseong01.bite.domain.store.dto.StoreSyncServiceType;

/**
 * store 도메인 테스트 공용 값. DB 없이 동기화를 검증할 때 쓴다.
 */
public final class StoreTestFixtures {

	/** 시드 기준 카테고리·지역 ID (CommonTestFixtures) */
	public static final int KOREAN_ID = 1;
	public static final int CAFE_ID = 6;
	public static final int GANGNAM_ID = 101;
	public static final int MAPO_ID = 100;

	public static final String GANGNAM_ADDRESS = "서울특별시 강남구 테헤란로 1";
	public static final String MAPO_ADDRESS = "서울특별시 마포구 월드컵로 1";

	/** 서울 강남 부근 EPSG:5174 좌표 */
	public static final double SRC_X = 202000.0;
	public static final double SRC_Y = 444000.0;

	private StoreTestFixtures() {
	}

	/** 시드 일부(CommonTestFixtures)를 읽는 실제 CommonFacade */
	public static CommonFacade commonFacade() {
		return commonFacade(CommonTestFixtures.baseCategories());
	}

	/** 카테고리 행을 정해 만드는 CommonFacade */
	public static CommonFacade commonFacade(List<CommonCategoryRow> categories) {
		CategoryService categoryService = new CategoryService(() -> categories);
		RegionService regionService = new RegionService(CommonTestFixtures::regions);
		return new CommonFacade(new CategoryMappingService(categoryService), new RegionMappingService(regionService),
			categoryService, regionService, new SpecialtyClassificationService(categoryService), new AreaNameService());
	}

	/** 일반음식점 한식, 영업 중, 강남 주소·좌표가 있는 행 */
	public static StoreSyncRow.StoreSyncRowBuilder openRow(String sourceKey) {
		return StoreSyncRow.builder()
			.serviceType(StoreSyncServiceType.GENERAL_RESTAURANT)
			.sourceKey(sourceKey)
			.name("바이트 식당")
			.roadAddress(GANGNAM_ADDRESS)
			.uptaeName("한식")
			.statusCode("01")
			.srcX(SRC_X)
			.srcY(SRC_Y);
	}
}
