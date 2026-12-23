package com.suseong01.bite.domain.store.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.suseong01.bite.domain.store.dto.StoreGeocodeResult;
import com.suseong01.bite.domain.store.dto.StoreGeocodeStatus;

/**
 * FUNC-STORE-010 공공데이터 좌표를 위경도로 변환
 */
class StoreGeocodeServiceTest {

	private final StoreGeocodeService geocodeService = new StoreGeocodeService();

	@Test
	@DisplayName("AC-STORE-010-01: 원본 좌표가 있으면 국내 범위의 위경도로 변환되고 OK가 된다")
	void convertsToKoreanLatLng() {
		// EPSG:5174 가원점(x_0=200000, y_0=500000)은 투영 원점(위도 38.0, 경도 127.0028902777778)으로
		// 돌아오며, towgs84 7-parameter 보정으로 수백 m 이내만 이동한다.
		StoreGeocodeResult result = geocodeService.convert(200000.0, 500000.0);

		assertThat(result.status()).isEqualTo(StoreGeocodeStatus.OK);
		assertThat(result.lat()).isNotNull();
		assertThat(result.lng()).isNotNull();
		assertThat(result.lat().doubleValue()).isBetween(37.99, 38.01);
		assertThat(result.lng().doubleValue()).isBetween(126.99, 127.01);
	}

	@Test
	@DisplayName("AC-STORE-010-01: 위경도는 소수 7자리로 저장한다 (DECIMAL(10,7))")
	void storesSevenDecimalPlaces() {
		StoreGeocodeResult result = geocodeService.convert(200000.0, 500000.0);

		assertThat(result.lat().scale()).isEqualTo(7);
		assertThat(result.lng().scale()).isEqualTo(7);
	}

	@Test
	@DisplayName("AC-STORE-010-02: 원본 좌표가 없으면(null 또는 0,0) MISSING이고 위경도는 null이다")
	void missingWhenNoSourceCoordinate() {
		for (StoreGeocodeResult result : new StoreGeocodeResult[] {
			geocodeService.convert(null, null),
			geocodeService.convert(200000.0, null),
			geocodeService.convert(null, 500000.0),
			geocodeService.convert(0.0, 0.0)}) {
			assertThat(result.status()).isEqualTo(StoreGeocodeStatus.MISSING);
			assertThat(result.lat()).isNull();
			assertThat(result.lng()).isNull();
		}
	}

	@Test
	@DisplayName("AC-STORE-010-03: 변환 결과가 국내 범위 밖이면 FAILED이고 위경도는 null이다")
	void failedWhenOutsideKorea() {
		// 가원점에서 북쪽으로 약 4,500km 떨어진 좌표 → 위도가 39를 크게 벗어난다
		StoreGeocodeResult result = geocodeService.convert(200000.0, 5_000_000.0);

		assertThat(result.status()).isEqualTo(StoreGeocodeStatus.FAILED);
		assertThat(result.lat()).isNull();
		assertThat(result.lng()).isNull();
	}
}
