package com.suseong01.bite.domain.common.facade;

import java.util.Optional;

import org.springframework.stereotype.Component;

import com.suseong01.bite.domain.common.dto.CommonSpecialtyClassification;
import com.suseong01.bite.domain.common.service.AreaNameService;
import com.suseong01.bite.domain.common.service.CategoryMappingService;
import com.suseong01.bite.domain.common.service.CategoryService;
import com.suseong01.bite.domain.common.service.RegionMappingService;
import com.suseong01.bite.domain.common.service.RegionService;
import com.suseong01.bite.domain.common.service.SpecialtyClassificationService;

import lombok.RequiredArgsConstructor;

/**
 * 다른 도메인(store·myp)이 쓰는 common 도메인의 공개 진입점.
 * 업무 규칙은 Service 에 있고 여기서는 전달만 한다. FUNC-COMMON-001, FUNC-COMMON-002, FUNC-COMMON-003, FUNC-COMMON-004
 */
@Component
@RequiredArgsConstructor
public class CommonFacade {

	private final CategoryMappingService categoryMappingService;
	private final RegionMappingService regionMappingService;
	private final CategoryService categoryService;
	private final RegionService regionService;
	private final SpecialtyClassificationService specialtyClassificationService;
	private final AreaNameService areaNameService;

	/** 지번·도로명 주소 → 화면에 보여 줄 동네 이름. 뽑지 못하면 null. FUNC-COMMON-004 */
	public String findAreaName(String jibunAddress, String roadAddress) {
		return areaNameService.findAreaName(jibunAddress, roadAddress);
	}

	/** 업태구분명 → 기본 카테고리 ID. 항상 기본 카테고리이며 모르는 업태는 "기타"다 */
	public int findBaseCategoryId(String uptaeName) {
		return categoryMappingService.findBaseCategoryId(uptaeName);
	}

	/** 주소 → 시군구 region ID. 해석할 수 없으면 빈 값(실패 건 기록은 호출하는 쪽이 한다) */
	public Optional<Integer> findRegionId(String roadAddress, String jibunAddress) {
		return regionMappingService.findRegionId(roadAddress, jibunAddress);
	}

	/**
	 * 상호명으로 정한 특화 카테고리. 근거가 없으면 ID 가 비어 있다. 가게 동기화와 일괄 분류용. FUNC-COMMON-002
	 */
	public CommonSpecialtyClassification classifySpecialty(String sourceKey, String storeName, Integer baseCategoryId) {
		return specialtyClassificationService.classify(sourceKey, storeName, baseCategoryId);
	}

	/** 특화 카테고리가 이 기본 카테고리에서 허용되는지. 리뷰 작성 검증용. FUNC-REVIEW-001 */
	public boolean isSpecialtyOf(Integer specialtyCategoryId, Integer baseCategoryId) {
		return categoryService.isSpecialtyOf(specialtyCategoryId, baseCategoryId);
	}

	/** 지역 ID(전국·시도·시군구)가 있는지. 가게 목록 필터 검증용. FUNC-STORE-004 */
	public boolean existsRegion(Integer regionId) {
		return regionService.existsRegion(regionId);
	}

	/** 시도 또는 시군구 ID 인지(전국 제외). 내 리뷰 지도의 지역 필터 검증용. FUNC-MYP-006 */
	public boolean isSubRegion(Integer regionId) {
		return regionService.isSubRegion(regionId);
	}

	/** 기본 카테고리 ID 인지. 가게 목록 필터 검증용. FUNC-STORE-004 */
	public boolean isBaseCategory(Integer categoryId) {
		return categoryService.isBaseCategory(categoryId);
	}

	/** 특화 카테고리 ID 인지. 가게 목록 필터 검증용. FUNC-STORE-004 */
	public boolean isSpecialtyCategory(Integer categoryId) {
		return categoryService.isSpecialtyCategory(categoryId);
	}

	/**
	 * 카테고리·지역 캐시를 비워 다음 조회 때 DB의 최신 시드를 읽게 한다.
	 * 가게 동기화 배치가 시작할 때 호출한다(시드를 고친 뒤 다음 동기화에서 다시 연결, FUNC-COMMON-003).
	 */
	public void refreshMasterData() {
		categoryService.evictCache();
		regionService.evictCache();
	}
}
