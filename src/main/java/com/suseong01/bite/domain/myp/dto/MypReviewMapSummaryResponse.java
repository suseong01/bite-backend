package com.suseong01.bite.domain.myp.dto;

import java.math.BigDecimal;

/**
 * 내 리뷰 지도 평균 별점 요약 응답. API-MYP-011
 */
public record MypReviewMapSummaryResponse(BigDecimal avgRating, long reviewCount) {
}
