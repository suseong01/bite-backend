package com.suseong01.bite.global.security;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotEmpty;

/**
 * CORS 설정값. application.yml 의 bite-backend.cors.* 를 담는다.
 *
 * @param allowedOrigins API 호출을 허용할 프론트 주소 (예: https://bite100.co.kr). 쿠키를 주고받으므로 * 는 쓸 수 없다.
 */
@Validated
@ConfigurationProperties(prefix = "bite-backend.cors")
public record CorsProperties(@NotEmpty List<String> allowedOrigins) {

}
