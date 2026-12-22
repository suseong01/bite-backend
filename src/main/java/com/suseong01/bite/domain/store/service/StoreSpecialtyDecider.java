package com.suseong01.bite.domain.store.service;

import org.springframework.stereotype.Component;

import com.suseong01.bite.domain.common.facade.CommonFacade;

import lombok.RequiredArgsConstructor;

/**
 * 가게에 저장할 특화 카테고리를 정한다. 가게 동기화와 일괄 분류가 같은 규칙을 쓴다. FUNC-COMMON-002
 * 현재 기본 카테고리에서 허용되는 기존 값은 누가 정했든 그대로 둔다(리뷰 보정값 보호).
 */
@Component
@RequiredArgsConstructor
public class StoreSpecialtyDecider {

	private final CommonFacade commonFacade;

	/**
	 * @param currentId 지금 저장된 특화 카테고리 ID. 없으면 {@code null}
	 * @param baseCategoryId 저장할 기본 카테고리 ID
	 * @return 저장할 특화 카테고리 ID. 정할 근거가 없으면 {@code null}
	 */
	public Integer decide(Integer currentId, String sourceKey, String storeName, Integer baseCategoryId) {
		if (commonFacade.isSpecialtyOf(currentId, baseCategoryId)) {
			return currentId;
		}
		return commonFacade.classifySpecialty(sourceKey, storeName, baseCategoryId).categoryId();
	}
}
