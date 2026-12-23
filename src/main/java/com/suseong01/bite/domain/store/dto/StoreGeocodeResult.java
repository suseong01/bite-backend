package com.suseong01.bite.domain.store.dto;

import java.math.BigDecimal;

import lombok.Builder;

/**
 * 좌표 변환 결과. FUNC-STORE-010
 * {@code status}가 {@code OK}가 아니면 {@code lat}·{@code lng}는 {@code null}이다.
 * 실제 {@code store} 반영은 호출하는 쪽(가게 동기화 FUNC-STORE-001)이 한다.
 */
@Builder
public record StoreGeocodeResult(BigDecimal lat, BigDecimal lng, StoreGeocodeStatus status) {

	public static StoreGeocodeResult missing() {
		return new StoreGeocodeResult(null, null, StoreGeocodeStatus.MISSING);
	}

	public static StoreGeocodeResult failed() {
		return new StoreGeocodeResult(null, null, StoreGeocodeStatus.FAILED);
	}

	public static StoreGeocodeResult ok(BigDecimal lat, BigDecimal lng) {
		return new StoreGeocodeResult(lat, lng, StoreGeocodeStatus.OK);
	}
}
