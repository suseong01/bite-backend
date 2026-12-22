package com.suseong01.bite.domain.store.service;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * 카카오 로컬 API 설정. application.yml 의 bite-backend.kakao.* 를 담는다. FUNC-STORE-012
 *
 * @param restApiKey REST API 키. 환경변수 KAKAO_REST_API_KEY 로만 받고 코드·로그에 남기지 않는다. 없으면 매칭하지 않는다.
 * @param keywordSearchUrl 키워드 검색 주소
 * @param connectTimeout 연결 타임아웃
 * @param readTimeout 응답 타임아웃. 가게 상세 요청이 기다리는 시간이므로 짧게 둔다
 * @param radiusMeters 가게 좌표 주변 검색 반경(m)
 */
@Validated
@ConfigurationProperties(prefix = "bite-backend.kakao")
public record StoreKakaoProperties(String restApiKey, @NotBlank String keywordSearchUrl,
	@NotNull Duration connectTimeout, @NotNull Duration readTimeout, @Min(1) @Max(20000) int radiusMeters) {

	/** REST API 키가 설정돼 있는지(값은 노출하지 않는다) */
	public boolean hasRestApiKey() {
		return restApiKey != null && !restApiKey.isBlank();
	}
}
