package com.suseong01.bite.domain.review.service;

import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.review.dto.LocationVerifiedBy;
import com.suseong01.bite.domain.review.dto.ReviewLocation;
import com.suseong01.bite.domain.review.exception.ReviewErrorCode;
import com.suseong01.bite.domain.store.dto.StoreLocation;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.util.GeoUtils;

import lombok.RequiredArgsConstructor;

/**
 * 리뷰 등록 때 실제 방문 여부를 판정하는 내부 서비스. FUNC-REVIEW-011
 * GPS(현재 위치가 반경 안) → PHOTO(촬영 위치가 반경 안인 사진 있음) → EXEMPT(가게 좌표 없음) 순으로 보고,
 * 모두 아니면 {@link ReviewErrorCode#LOCATION_NOT_VERIFIED}로 거부한다.
 * 위치 좌표는 판정에만 쓰고 저장·로그 어디에도 남기지 않는다(AC-REVIEW-011-05). 저장은 리뷰 작성이 맡는다.
 */
@Service
@RequiredArgsConstructor
public class LocationVerificationService {

	private final ReviewPhotoProperties properties;

	/**
	 * 방문 위치를 판정한다. FUNC-REVIEW-011
	 *
	 * @param store 가게 상태·좌표. 좌표가 없으면(=geocode_status ≠ OK) 거리를 잴 수 없어 면제한다
	 * @param location 요청의 현재 위치. 위치 권한 거부 시 null 이거나 좌표가 비어 있을 수 있다
	 * @param hasGeoVerifiedPhoto 첨부 사진 중 촬영 위치가 반경 안인(geo_verified) 사진이 하나라도 있는지
	 * @return 통과 방식(GPS·PHOTO·EXEMPT)
	 * @throws BusinessException 현재 위치도 사진도 반경 밖이면 {@link ReviewErrorCode#LOCATION_NOT_VERIFIED}
	 */
	public LocationVerifiedBy verify(StoreLocation store, ReviewLocation location, boolean hasGeoVerifiedPhoto) {
		if (store == null || !store.hasCoordinates()) {
			return LocationVerifiedBy.EXEMPT;
		}
		if (location != null && location.hasCoordinates()
			&& GeoUtils.distanceMeters(store.getLat(), store.getLng(), location.lat(), location.lng())
				<= properties.geoRadiusMeters()) {
			return LocationVerifiedBy.GPS;
		}
		if (hasGeoVerifiedPhoto) {
			return LocationVerifiedBy.PHOTO;
		}
		throw new BusinessException(ReviewErrorCode.LOCATION_NOT_VERIFIED);
	}
}
