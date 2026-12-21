package com.suseong01.bite.domain.review.service;

import java.math.BigDecimal;

import org.springframework.stereotype.Component;

/**
 * MY 화면의 BITE 평균(전체 반영 리뷰 평균 μg) 캐시. 다음 배치까지 유지한다. FUNC-RANKING-006 3-5
 * 반영 리뷰가 없으면 null 이다. 서버를 다시 켜면 비므로 다음 배치 전까지는 null 로 읽힌다.
 */
@Component
public class ReviewBiteAverageCache {

	private volatile BigDecimal value;

	public void update(BigDecimal average) {
		this.value = average;
	}

	/** 반영 리뷰가 없거나 아직 계산 전이면 null */
	public BigDecimal get() {
		return value;
	}
}
