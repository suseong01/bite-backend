package com.suseong01.bite.domain.store.service;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import com.suseong01.bite.domain.store.dto.StoreSyncServiceType;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * 공공데이터 인허가 API 설정. application.yml 의 bite-backend.public-data.* 를 담는다. FUNC-STORE-001
 *
 * @param serviceKey 공공데이터포털 인증키(디코딩된 원문). 환경변수 PUBLIC_DATA_API_KEY 로만 받고 코드·로그에 남기지 않는다.
 * @param generalRestaurantUrl 일반음식점 조회 서비스 주소
 * @param restRestaurantUrl 휴게음식점 조회 서비스 주소
 * @param bakeryUrl 제과점영업 조회 서비스 주소
 * @param pageSize 한 번에 받는 건수(API 최대 100)
 * @param maxAttempts 한 페이지 요청 최대 시도 횟수(첫 시도 포함, 기본 3)
 * @param retryDelay 재시도 사이 대기 시간
 */
@Validated
@ConfigurationProperties(prefix = "bite-backend.public-data")
public record StorePublicDataProperties(String serviceKey, @NotBlank String generalRestaurantUrl,
	@NotBlank String restRestaurantUrl, @NotBlank String bakeryUrl, @Min(1) int pageSize,
	@Min(1) int maxAttempts, @NotNull Duration retryDelay) {

	/** 업종에 맞는 서비스 주소 */
	public String urlOf(StoreSyncServiceType serviceType) {
		return switch (serviceType) {
			case GENERAL_RESTAURANT -> generalRestaurantUrl;
			case REST_RESTAURANT -> restRestaurantUrl;
			case BAKERY -> bakeryUrl;
		};
	}

	/** 인증키가 설정돼 있는지(값은 노출하지 않는다) */
	public boolean hasServiceKey() {
		return serviceKey != null && !serviceKey.isBlank();
	}
}
