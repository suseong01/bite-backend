package com.suseong01.bite.domain.myp.dto;

import java.util.List;

import com.suseong01.bite.domain.review.dto.ReviewMapPin;

/**
 * 내 리뷰 지도 핀 응답. API-MYP-010
 */
public record MypReviewMapPinsResponse(List<ReviewMapPin> items, boolean truncated) {
}
