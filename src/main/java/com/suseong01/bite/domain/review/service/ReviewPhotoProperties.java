package com.suseong01.bite.domain.review.service;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * 리뷰 사진 설정. application.yml 의 bite-backend.review.* 를 담는다. FUNC-REVIEW-002
 *
 * @param geoRadiusMeters EXIF 촬영 위치가 가게 좌표로부터 이 거리(m) 안이면 geoVerified=true (확정 500m)
 */
@Validated
@ConfigurationProperties(prefix = "bite-backend.review")
public record ReviewPhotoProperties(@NotNull @Positive Integer geoRadiusMeters) {

}
