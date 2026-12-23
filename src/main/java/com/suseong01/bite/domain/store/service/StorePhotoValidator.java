package com.suseong01.bite.domain.store.service;

import org.springframework.stereotype.Component;

import com.suseong01.bite.domain.store.dto.StorePhotoCondition;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalErrorCode;

/**
 * 가게 사진 목록 요청의 가게 ID·페이지를 검증하고 조회 조건으로 바꾼다. FUNC-STORE-017
 * DB 는 보지 않는다. 가게 존재 여부는 서비스가 확인한다.
 */
@Component
public class StorePhotoValidator {

	static final int DEFAULT_PAGE = 0;
	static final int DEFAULT_SIZE = 20;
	static final int MAX_SIZE = 50;

	/**
	 * 가게 ID 는 1 이상이어야 한다.
	 *
	 * @throws BusinessException {@link GlobalErrorCode#INVALID_INPUT}
	 */
	public void validateStoreId(Long storeId) {
		if (storeId == null || storeId < 1) {
			throw new BusinessException(GlobalErrorCode.INVALID_INPUT);
		}
	}

	/**
	 * @param page 없으면 0
	 * @param size 없으면 20
	 * @throws BusinessException page 가 음수이거나 size 가 1~50 밖이면 {@link GlobalErrorCode#INVALID_INPUT}
	 */
	public StorePhotoCondition validate(Long storeId, Integer page, Integer size) {
		validateStoreId(storeId);
		int pageNumber = page == null ? DEFAULT_PAGE : page;
		int pageSize = size == null ? DEFAULT_SIZE : size;
		if (pageNumber < 0 || pageSize < 1 || pageSize > MAX_SIZE) {
			throw new BusinessException(GlobalErrorCode.INVALID_INPUT);
		}
		return new StorePhotoCondition(storeId, pageNumber, pageSize);
	}
}
