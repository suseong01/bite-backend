package com.suseong01.bite.domain.ranking.service;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * 랭킹 후보 기준. application.yml 의 bite-backend.ranking.* 를 담는다. FUNC-RANKING-001
 * 기준값은 코드 상수가 아니라 설정이라 DB 변경 없이 조정하고, 바꾸면 다음 배치부터 적용된다.
 *
 * @param minReviewCount 반영 리뷰가 이 수 이상인 가게만 후보(기본 10)
 * @param minReviewerCount 반영 리뷰어가 이 수 이상인 가게만 후보(기본 8)
 */
@Validated
@ConfigurationProperties(prefix = "bite-backend.ranking")
public record RankingProperties(@NotNull @Min(1) Integer minReviewCount, @NotNull @Min(1) Integer minReviewerCount) {

}
