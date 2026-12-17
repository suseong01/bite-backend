package com.suseong01.bite.domain.review.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import com.suseong01.bite.domain.review.dto.LocationVerifiedBy;
import com.suseong01.bite.domain.review.dto.ReviewLocation;
import com.suseong01.bite.domain.store.dto.StoreLocation;
import com.suseong01.bite.domain.store.dto.StoreStatus;
import com.suseong01.bite.global.exception.BusinessException;

/**
 * 방문 위치 인증 서비스. GPS → PHOTO → EXEMPT 판정과 거부. FUNC-REVIEW-011
 */
class LocationVerificationServiceTest {

	private static final int RADIUS_METERS = 500;
	/** 지구 평균 반지름(m). GeoUtils 와 같은 값으로 경계 좌표를 역산한다 */
	private static final double EARTH_RADIUS_METERS = 6_371_000.0;
	private static final double STORE_LAT = 37.0;
	private static final double STORE_LNG = 127.0;

	private LocationVerificationService service;

	@BeforeEach
	void setUp() {
		service = new LocationVerificationService(new ReviewPhotoProperties(RADIUS_METERS));
	}

	private StoreLocation storeWithCoordinates() {
		return StoreLocation.builder().status(StoreStatus.OPEN).lat(STORE_LAT).lng(STORE_LNG).build();
	}

	private StoreLocation storeWithoutCoordinates() {
		return StoreLocation.builder().status(StoreStatus.OPEN).lat(null).lng(null).build();
	}

	/** 가게에서 정북으로 meters 만큼 떨어진 현재 위치. 자오선 거리는 Haversine 으로 meters 와 같다 */
	private ReviewLocation pointNorthOf(double meters) {
		double latOffset = Math.toDegrees(meters / EARTH_RADIUS_METERS);
		return new ReviewLocation(STORE_LAT + latOffset, STORE_LNG);
	}

	@Nested
	@DisplayName("가게 좌표가 없으면")
	class NoStoreCoordinates {

		@Test
		@DisplayName("location·사진이 없어도 EXEMPT 로 면제한다 (AC-REVIEW-011-04)")
		void exemptWhenStoreHasNoCoordinates() {
			LocationVerifiedBy result = service.verify(storeWithoutCoordinates(), null, false);

			assertThat(result).isEqualTo(LocationVerifiedBy.EXEMPT);
		}

		@Test
		@DisplayName("store 자체가 null 이어도 EXEMPT 로 면제한다")
		void exemptWhenStoreIsNull() {
			LocationVerifiedBy result = service.verify(null, pointNorthOf(10_000), false);

			assertThat(result).isEqualTo(LocationVerifiedBy.EXEMPT);
		}
	}

	@Nested
	@DisplayName("현재 위치(GPS)")
	class Gps {

		@Test
		@DisplayName("반경 안이면 GPS 로 통과한다 (AC-REVIEW-011-01)")
		void gpsWhenInsideRadius() {
			LocationVerifiedBy result = service.verify(storeWithCoordinates(), pointNorthOf(100), false);

			assertThat(result).isEqualTo(LocationVerifiedBy.GPS);
		}

		@Test
		@DisplayName("경계값: 정확히 500m 지점이면 GPS 로 통과한다")
		void gpsAtExactBoundary() {
			LocationVerifiedBy result = service.verify(storeWithCoordinates(), pointNorthOf(RADIUS_METERS), false);

			assertThat(result).isEqualTo(LocationVerifiedBy.GPS);
		}

		@Test
		@DisplayName("경계값: 반경을 살짝 넘고 사진이 없으면 거부한다")
		void rejectJustOutsideBoundary() {
			StoreLocation store = storeWithCoordinates();
			ReviewLocation justOutside = pointNorthOf(RADIUS_METERS + 10);

			assertThatThrownBy(() -> service.verify(store, justOutside, false))
				.isInstanceOf(BusinessException.class);
		}
	}

	@Nested
	@DisplayName("사진(PHOTO)")
	class Photo {

		@Test
		@DisplayName("현재 위치가 반경 밖이어도 geo_verified 사진이 있으면 PHOTO 로 통과한다 (AC-REVIEW-011-02)")
		void photoWhenOutsideButHasGeoVerifiedPhoto() {
			LocationVerifiedBy result = service.verify(storeWithCoordinates(), pointNorthOf(RADIUS_METERS + 10), true);

			assertThat(result).isEqualTo(LocationVerifiedBy.PHOTO);
		}

		@Test
		@DisplayName("위치 권한 거부(location=null)여도 geo_verified 사진이 있으면 PHOTO 로 통과한다")
		void photoWhenNoLocationButHasGeoVerifiedPhoto() {
			LocationVerifiedBy result = service.verify(storeWithCoordinates(), null, true);

			assertThat(result).isEqualTo(LocationVerifiedBy.PHOTO);
		}

		@Test
		@DisplayName("GPS 가 통과하면 사진이 있어도 GPS 를 우선한다")
		void gpsTakesPrecedenceOverPhoto() {
			LocationVerifiedBy result = service.verify(storeWithCoordinates(), pointNorthOf(100), true);

			assertThat(result).isEqualTo(LocationVerifiedBy.GPS);
		}
	}

	@Nested
	@DisplayName("둘 다 아니면")
	class Rejected {

		@Test
		@DisplayName("현재 위치가 반경 밖이고 사진이 없으면 LOCATION_NOT_VERIFIED 로 거부한다 (AC-REVIEW-011-03)")
		void rejectWhenOutsideAndNoPhoto() {
			StoreLocation store = storeWithCoordinates();
			ReviewLocation outside = pointNorthOf(10_000);

			assertThatThrownBy(() -> service.verify(store, outside, false))
				.isInstanceOf(BusinessException.class);
		}

		@Test
		@DisplayName("위치 권한 거부(location=null) + 사진 없음이면 거부한다")
		void rejectWhenNoLocationAndNoPhoto() {
			StoreLocation store = storeWithCoordinates();

			assertThatThrownBy(() -> service.verify(store, null, false))
				.isInstanceOf(BusinessException.class);
		}

		@Test
		@DisplayName("location 좌표가 비어 있고(lat·lng null) 사진도 없으면 거부한다")
		void rejectWhenLocationHasNoCoordinatesAndNoPhoto() {
			StoreLocation store = storeWithCoordinates();
			ReviewLocation empty = new ReviewLocation(null, null);

			assertThatThrownBy(() -> service.verify(store, empty, false))
				.isInstanceOf(BusinessException.class);
		}
	}
}
