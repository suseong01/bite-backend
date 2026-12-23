package com.suseong01.bite.global.util;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Haversine 거리 계산. FUNC-REVIEW-002
 */
class GeoUtilsTest {

	@Test
	@DisplayName("같은 좌표는 0m")
	void samePointIsZero() {
		assertThat(GeoUtils.distanceMeters(37.5, 127.0, 37.5, 127.0)).isZero();
	}

	@Test
	@DisplayName("위도 1도 차이는 약 111km")
	void oneDegreeLatitude() {
		double d = GeoUtils.distanceMeters(37.0, 127.0, 38.0, 127.0);
		assertThat(d).isCloseTo(111_195, org.assertj.core.data.Offset.offset(500.0));
	}

	@Test
	@DisplayName("가까운 두 점(약 100m 이내) 거리가 반경 판정에 쓸 만큼 정확하다")
	void shortDistance() {
		// 위도 0.0009도 ≈ 100m
		double d = GeoUtils.distanceMeters(37.50000, 127.0, 37.50090, 127.0);
		assertThat(d).isCloseTo(100.0, org.assertj.core.data.Offset.offset(2.0));
	}
}
