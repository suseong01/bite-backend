package com.suseong01.bite.domain.store.dto;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 검증을 마친 내 주변 조회 조건. FUNC-STORE-007
 * 반경을 감싸는 위경도 사각형({@code minLat} 등)은 거리 계산 전에 {@code (lat, lng)} 인덱스로 거르는 데 쓴다.
 * 요청 좌표는 저장하거나 로그에 남기지 않는다.
 *
 * @param radius     반경(m)
 * @param categoryId 기본 카테고리 ID. 없으면 null
 * @param page       0부터 시작하는 페이지 번호
 * @param size       페이지 크기(1~50)
 */
public record StoreNearbyCondition(
	BigDecimal lat,
	BigDecimal lng,
	int radius,
	Integer categoryId,
	int page,
	int size) {

	/** Haversine 거리 계산에 쓰는 지구 반지름(m). 매퍼 XML 의 값과 같아야 한다 */
	private static final double EARTH_RADIUS_M = 6_371_000;
	/** 사각형이 원을 빠뜨리지 않도록 두는 여유. 사각형 밖으로 나간 가게는 거리 계산에서 다시 걸러진다 */
	private static final double BOX_MARGIN = 1.01;

	public BigDecimal minLat() {
		return toCoordinate(lat.doubleValue() - latDelta(), RoundingMode.FLOOR);
	}

	public BigDecimal maxLat() {
		return toCoordinate(lat.doubleValue() + latDelta(), RoundingMode.CEILING);
	}

	public BigDecimal minLng() {
		return toCoordinate(lng.doubleValue() - lngDelta(), RoundingMode.FLOOR);
	}

	public BigDecimal maxLng() {
		return toCoordinate(lng.doubleValue() + lngDelta(), RoundingMode.CEILING);
	}

	/** SQL {@code LIMIT} 에 넘길 건너뛸 행 수 */
	public long offset() {
		return (long) page * size;
	}

	private double latDelta() {
		return Math.toDegrees(radius / EARTH_RADIUS_M) * BOX_MARGIN;
	}

	/** 경도 1도의 길이는 위도가 높을수록 짧아진다. 극지방에서는 0 으로 나누지 않게 전체 경도로 넓힌다 */
	private double lngDelta() {
		double cos = Math.cos(Math.toRadians(lat.doubleValue()));
		return Math.min(latDelta() / Math.max(cos, 1e-6), 360);
	}

	private static BigDecimal toCoordinate(double value, RoundingMode roundingMode) {
		return BigDecimal.valueOf(value).setScale(7, roundingMode);
	}
}
