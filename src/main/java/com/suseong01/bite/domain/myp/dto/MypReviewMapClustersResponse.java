package com.suseong01.bite.domain.myp.dto;

import java.util.List;

import com.suseong01.bite.domain.review.dto.ReviewMapCluster;

/**
 * 내 리뷰 지도 지역 묶음 응답. API-MYP-009
 */
public record MypReviewMapClustersResponse(List<ReviewMapCluster> items) {
}
