package com.suseong01.bite.domain.store.service;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * 한국관광공사 TourAPI 설정. application.yml 의 bite-backend.tour-api.* 를 담는다. FUNC-STORE-008
 *
 * @param serviceKey     공공데이터포털 인증키(디코딩된 원문). 환경변수 TOUR_API_SERVICE_KEY 로만 받고 코드·로그에 남기지 않는다.
 *                       없으면 조회하지 않는다.
 * @param locationUrl    위치기반 관광정보 조회 주소
 * @param connectTimeout 연결 타임아웃
 * @param readTimeout    응답 타임아웃. 가게 상세 요청이 기다리는 시간이므로 짧게 둔다
 * @param radiusMeters   가게 좌표 주변 검색 반경(m)
 * @param cardWaitTimeout 가게 카드 응답이 사진 조회를 기다리는 최대 시간
 * @param cardDailyLimit  가게 카드가 하루에 쓰는 호출 수 한도. 나머지는 상세 조회 몫이다
 */
@Validated
@ConfigurationProperties(prefix = "bite-backend.tour-api")
public record StoreTourApiProperties(String serviceKey, @NotBlank String locationUrl,
	@NotNull Duration connectTimeout, @NotNull Duration readTimeout, @Min(1) @Max(20000) int radiusMeters,
	@NotNull Duration cardWaitTimeout, @Min(0) int cardDailyLimit) {

	/** 인증키가 설정돼 있는지(값은 노출하지 않는다) */
	public boolean hasServiceKey() {
		return serviceKey != null && !serviceKey.isBlank();
	}
}
