package com.suseong01.bite.domain.store.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.suseong01.bite.domain.common.facade.CommonFacade;
import com.suseong01.bite.domain.store.dto.StoreMapCondition;
import com.suseong01.bite.domain.store.dto.StoreNearbyCondition;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalErrorCode;

/**
 * 지도 범위·내 주변 입력 검증. FUNC-STORE-006, FUNC-STORE-007, AC-STORE-006-03, AC-STORE-007-03
 */
class StoreMapValidatorTest {

	private CommonFacade commonFacade;
	private StoreMapValidator validator;

	@BeforeEach
	void setUp() {
		commonFacade = mock(CommonFacade.class);
		validator = new StoreMapValidator(commonFacade);
	}

	private static BigDecimal number(String value) {
		return value == null ? null : new BigDecimal(value);
	}

	private void assertInvalid(Runnable call) {
		assertThatThrownBy(call::run)
			.isInstanceOfSatisfying(BusinessException.class,
				e -> assertThat(e.getErrorCode()).isEqualTo(GlobalErrorCode.INVALID_INPUT));
	}

	@Test
	@DisplayName("limit 를 안 보내면 200 이고 좌표는 소수 7자리가 된다")
	void mapDefaults() {
		StoreMapCondition condition = validator.validateMap(number("37.5"), number("126.9"), number("37.6"),
			number("127"), null, null);

		assertThat(condition.limit()).isEqualTo(200);
		assertThat(condition.fetchSize()).isEqualTo(201);
		assertThat(condition.swLat()).isEqualTo(new BigDecimal("37.5000000"));
		assertThat(condition.neLng()).isEqualTo(new BigDecimal("127.0000000"));
	}

	@Test
	@DisplayName("지수 표기처럼 아주 작은 값도 소수 7자리로 줄인다")
	void mapHugeExponent() {
		StoreMapCondition condition = validator.validateMap(number("1E-999999999"), number("1"), number("2"),
			number("2"), null, null);

		assertThat(condition.swLat()).isEqualTo(new BigDecimal("0.0000000"));
	}

	@ParameterizedTest
	@CsvSource(nullValues = "null", value = {
		"null, 126.9, 37.6, 127.0",
		"37.5, null, 37.6, 127.0",
		"37.5, 126.9, null, 127.0",
		"37.5, 126.9, 37.6, null",
		"-90.1, 126.9, 37.6, 127.0",
		"37.5, 126.9, 90.1, 127.0",
		"37.5, -180.1, 37.6, 127.0",
		"37.5, 126.9, 37.6, 180.1",
		"37.6, 126.9, 37.6, 127.0",
		"37.7, 126.9, 37.6, 127.0",
		"37.5, 127.0, 37.6, 127.0",
		"37.5, 127.1, 37.6, 127.0"
	})
	@DisplayName("좌표 누락·범위 밖·남서가 북동보다 크거나 같으면 INVALID_INPUT")
	void mapInvalidCoordinates(String swLat, String swLng, String neLat, String neLng) {
		assertInvalid(() -> validator.validateMap(number(swLat), number(swLng), number(neLat), number(neLng),
			null, null));
	}

	@ParameterizedTest
	@ValueSource(ints = {0, 501})
	@DisplayName("limit 는 1~500 이다")
	void mapInvalidLimit(int limit) {
		assertInvalid(() -> validator.validateMap(number("37.5"), number("126.9"), number("37.6"), number("127"),
			null, limit));
	}

	@Test
	@DisplayName("기본 카테고리가 아닌 categoryId 는 INVALID_INPUT")
	void invalidCategory() {
		when(commonFacade.isBaseCategory(3)).thenReturn(true);

		assertThat(validator.validateNearby(number("37.5"), number("127"), 500, 3, null, null).categoryId())
			.isEqualTo(3);
		assertInvalid(() -> validator.validateNearby(number("37.5"), number("127"), 500, 99, null, null));
		assertInvalid(() -> validator.validateMap(number("37.5"), number("126.9"), number("37.6"), number("127"),
			99, null));
	}

	@Test
	@DisplayName("page 는 0, size 는 20 이 기본이다")
	void nearbyDefaults() {
		StoreNearbyCondition condition = validator.validateNearby(number("37.5"), number("127"), 1000, null,
			null, null);

		assertThat(condition.page()).isZero();
		assertThat(condition.size()).isEqualTo(20);
	}

	@ParameterizedTest
	@CsvSource(nullValues = "null", value = {
		"null, 127.0, 500, 0, 20",
		"37.5, null, 500, 0, 20",
		"90.1, 127.0, 500, 0, 20",
		"37.5, 180.1, 500, 0, 20",
		"37.5, 127.0, null, 0, 20",
		"37.5, 127.0, 700, 0, 20",
		"37.5, 127.0, 500, -1, 20",
		"37.5, 127.0, 500, 0, 0",
		"37.5, 127.0, 500, 0, 51"
	})
	@DisplayName("좌표·반경·page·size 오류는 INVALID_INPUT")
	void nearbyInvalid(String lat, String lng, Integer radius, Integer page, Integer size) {
		assertInvalid(() -> validator.validateNearby(number(lat), number(lng), radius, null, page, size));
	}

	@ParameterizedTest
	@ValueSource(ints = {500, 1000, 3000})
	@DisplayName("사각형은 반경만큼 떨어진 동서남북 지점을 모두 감싼다")
	void nearbyBoxCoversRadius(int radius) {
		StoreNearbyCondition condition = validator.validateNearby(number("37.5563000"), number("126.9236000"),
			radius, null, null, null);
		// 위도 1도 ≈ 111,195m, 경도 1도는 cos(위도)를 곱한 값
		double latStep = radius / 111_195.0;
		double lngStep = radius / (111_195.0 * Math.cos(Math.toRadians(37.5563)));

		assertThat(condition.minLat().doubleValue()).isLessThanOrEqualTo(37.5563 - latStep);
		assertThat(condition.maxLat().doubleValue()).isGreaterThanOrEqualTo(37.5563 + latStep);
		assertThat(condition.minLng().doubleValue()).isLessThanOrEqualTo(126.9236 - lngStep);
		assertThat(condition.maxLng().doubleValue()).isGreaterThanOrEqualTo(126.9236 + lngStep);
		assertThat(condition.maxLat().doubleValue()).isLessThan(37.5563 + latStep * 1.1);
		assertThat(condition.maxLng().doubleValue()).isLessThan(126.9236 + lngStep * 1.1);
	}

	@Test
	@DisplayName("극지방에서도 사각형 계산이 깨지지 않는다")
	void nearbyBoxAtPole() {
		StoreNearbyCondition condition = validator.validateNearby(number("90"), number("0"), 3000, null, null, null);

		assertThat(condition.minLng().doubleValue()).isLessThanOrEqualTo(-180);
		assertThat(condition.maxLng().doubleValue()).isGreaterThanOrEqualTo(180);
	}
}
