package com.suseong01.bite.domain.myp.service;

import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.myp.dto.MypRatingStatsResponse;
import com.suseong01.bite.domain.review.dto.ReviewRatingStats;
import com.suseong01.bite.domain.review.facade.ReviewFacade;

import lombok.RequiredArgsConstructor;

/**
 * MY 평점 통계 API 의 응답 조립. FUNC-MYP-011
 */
@Service
@RequiredArgsConstructor
public class MypRatingStatService {

	private final ReviewFacade reviewFacade;

	public MypRatingStatsResponse find(Long memberId) {
		ReviewRatingStats stats = reviewFacade.findRatingStats(memberId);
		return new MypRatingStatsResponse(stats.myAvg(), stats.biteAvg(), stats.diff(), stats.reviewCount(),
			stats.distribution(), stats.calculatedAt());
	}
}
