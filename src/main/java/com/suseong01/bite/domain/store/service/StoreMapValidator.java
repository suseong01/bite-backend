package com.suseong01.bite.domain.store.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Set;

import org.springframework.stereotype.Component;

import com.suseong01.bite.domain.common.facade.CommonFacade;
import com.suseong01.bite.domain.store.dto.StoreMapCondition;
import com.suseong01.bite.domain.store.dto.StoreNearbyCondition;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalErrorCode;

import lombok.RequiredArgsConstructor;

/**
 * 지도 범위·내 주변 요청을 검증하고 조회 조건으로 바꾼다. FUNC-STORE-006, FUNC-STORE-007
 * 모든 입력 오류는 {@link GlobalErrorCode#INVALID_INPUT} 이다.
 */
@Component
@RequiredArgsConstructor
public class StoreMapValidator {

	static final int DEFAULT_LIMIT = 200;
	static final int MAX_LIMIT = 500;
	static final int DEFAULT_PAGE = 0;
	static final int DEFAULT_SIZE = 20;
	static final int MAX_SIZE = 50;

	private static final Set<Integer> RADII = Set.of(500, 1000, 3000);
	private static final BigDecimal MAX_LAT = BigDecimal.valueOf(90);
	private static final BigDecimal MAX_LNG = BigDecimal.valueOf(180);

	private final CommonFacade commonFacade;

	/**
	 * @param limit 없으면 200
	 * @throws BusinessException 좌표 누락·범위 밖, 남서가 북동보다 크거나 같음, limit·categoryId 오류
	 */
	public StoreMapCondition validateMap(BigDecimal swLat, BigDecimal swLng, BigDecimal neLat, BigDecimal neLng,
		Integer categoryId, Integer limit) {
		BigDecimal south = toCoordinate(swLat, MAX_LAT);
		BigDecimal west = toCoordinate(swLng, MAX_LNG);
		BigDecimal north = toCoordinate(neLat, MAX_LAT);
		BigDecimal east = toCoordinate(neLng, MAX_LNG);
		if (south.compareTo(north) >= 0 || west.compareTo(east) >= 0) {
			throw invalidInput();
		}
		int maxCount = limit == null ? DEFAULT_LIMIT : limit;
		if (maxCount < 1 || maxCount > MAX_LIMIT) {
			throw invalidInput();
		}
		validateCategory(categoryId);
		return new StoreMapCondition(south, west, north, east, categoryId, maxCount);
	}

	/**
	 * @param radius 500, 1000, 3000 중 하나
	 * @param page   없으면 0
	 * @param size   없으면 20
	 * @throws BusinessException 좌표 누락·범위 밖, 허용하지 않는 반경, page·size·categoryId 오류
	 */
	public StoreNearbyCondition validateNearby(BigDecimal lat, BigDecimal lng, Integer radius, Integer categoryId,
		Integer page, Integer size) {
		BigDecimal latitude = toCoordinate(lat, MAX_LAT);
		BigDecimal longitude = toCoordinate(lng, MAX_LNG);
		if (radius == null || !RADII.contains(radius)) {
			throw invalidInput();
		}
		int pageNumber = page == null ? DEFAULT_PAGE : page;
		int pageSize = size == null ? DEFAULT_SIZE : size;
		if (pageNumber < 0 || pageSize < 1 || pageSize > MAX_SIZE) {
			throw invalidInput();
		}
		validateCategory(categoryId);
		return new StoreNearbyCondition(latitude, longitude, radius, categoryId, pageNumber, pageSize);
	}

	/**
	 * 필수 좌표의 범위를 확인하고 {@code store.lat·lng} 와 같은 소수 7자리로 맞춘다.
	 * 지수 표기({@code 1E-999999999})가 SQL 에서 아주 긴 문자열로 풀리지 않도록 double 을 거쳐 다시 만든다.
	 */
	private BigDecimal toCoordinate(BigDecimal value, BigDecimal max) {
		if (value == null || value.compareTo(max.negate()) < 0 || value.compareTo(max) > 0) {
			throw invalidInput();
		}
		return BigDecimal.valueOf(value.doubleValue()).setScale(7, RoundingMode.HALF_UP);
	}

	private void validateCategory(Integer categoryId) {
		if (categoryId != null && !commonFacade.isBaseCategory(categoryId)) {
			throw invalidInput();
		}
	}

	private BusinessException invalidInput() {
		return new BusinessException(GlobalErrorCode.INVALID_INPUT);
	}
}
