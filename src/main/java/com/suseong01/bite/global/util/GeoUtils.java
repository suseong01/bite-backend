package com.suseong01.bite.global.util;

/**
 * 두 WGS84 좌표 사이의 거리 계산. FUNC-REVIEW-002
 */
public final class GeoUtils {

	/** 지구 평균 반지름(m) */
	private static final double EARTH_RADIUS_METERS = 6_371_000.0;

	private GeoUtils() {
	}

	/**
	 * 두 좌표 사이의 대원 거리(Haversine)를 미터로 돌려준다.
	 */
	public static double distanceMeters(double lat1, double lng1, double lat2, double lng2) {
		double dLat = Math.toRadians(lat2 - lat1);
		double dLng = Math.toRadians(lng2 - lng1);
		double sinLat = Math.sin(dLat / 2);
		double sinLng = Math.sin(dLng / 2);
		double a = sinLat * sinLat
			+ Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) * sinLng * sinLng;
		double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
		return EARTH_RADIUS_METERS * c;
	}
}
