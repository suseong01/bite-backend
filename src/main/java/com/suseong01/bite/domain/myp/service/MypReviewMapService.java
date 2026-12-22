package com.suseong01.bite.domain.myp.service;

import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.myp.dto.MypReviewMapClustersResponse;
import com.suseong01.bite.domain.myp.dto.MypReviewMapPinsResponse;
import com.suseong01.bite.domain.myp.dto.MypReviewMapSummaryResponse;
import com.suseong01.bite.domain.review.dto.ReviewMapArea;
import com.suseong01.bite.domain.review.dto.ReviewMapPins;
import com.suseong01.bite.domain.review.dto.ReviewMapSummary;
import com.suseong01.bite.domain.review.facade.ReviewFacade;

import lombok.RequiredArgsConstructor;

/**
 * 내 리뷰 지도 API 의 응답 조립. 데이터와 업무 규칙은 review 도메인에 있다. FUNC-MYP-006·008·010
 */
@Service
@RequiredArgsConstructor
public class MypReviewMapService {

	private final ReviewFacade reviewFacade;

	public MypReviewMapClustersResponse clusters(Long memberId, Integer year, Integer categoryId) {
		return new MypReviewMapClustersResponse(reviewFacade.findMapClusters(memberId, year, categoryId));
	}

	public MypReviewMapPinsResponse pins(Long memberId, ReviewMapArea area, Integer year, Integer categoryId) {
		ReviewMapPins pins = reviewFacade.findMapPins(memberId, area, year, categoryId);
		return new MypReviewMapPinsResponse(pins.items(), pins.truncated());
	}

	public MypReviewMapSummaryResponse summary(Long memberId, Integer year, Integer categoryId, Integer regionId) {
		ReviewMapSummary summary = reviewFacade.findMapSummary(memberId, year, categoryId, regionId);
		return new MypReviewMapSummaryResponse(summary.getAvgRating(), summary.getReviewCount());
	}
}
