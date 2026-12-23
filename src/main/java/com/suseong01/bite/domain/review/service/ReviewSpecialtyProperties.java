package com.suseong01.bite.domain.review.service;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * 특화 카테고리 2차 보정 기준. application.yml 의 bite-backend.specialty.* FUNC-COMMON-002
 *
 * @param minVotes        유효 선택이 이 건수 이상이어야 보정한다
 * @param minSharePercent 1위의 비율(%)이 이 값 이상이어야 보정한다
 */
@Validated
@ConfigurationProperties(prefix = "bite-backend.specialty")
public record ReviewSpecialtyProperties(
	@NotNull @Min(1) Integer minVotes,
	@NotNull @Min(1) @Max(100) Integer minSharePercent) {
}
