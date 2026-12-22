package com.suseong01.bite.domain.review.service;

import java.math.BigDecimal;
import java.util.function.Supplier;

import org.springframework.stereotype.Component;

/**
 * MY 화면의 BITE 평균(전체 반영 리뷰 평균 μg) 캐시. 다음 배치까지 유지한다. FUNC-RANKING-006 3-5
 * 반영 리뷰가 없으면 null 이다. 서버를 다시 켜 비어 있으면 처음 읽을 때 다시 계산해 채운다.
 */
@Component
public class ReviewBiteAverageCache {

	private volatile BigDecimal value;

	public synchronized void update(BigDecimal average) {
		this.value = average;
	}

	/** 비어 있으면 loader 로 계산해 채운다. 배치가 넣은 값은 덮어쓰지 않는다 */
	public synchronized BigDecimal getOrLoad(Supplier<BigDecimal> loader) {
		if (value == null) {
			value = loader.get();
		}
		return value;
	}

	/** 반영 리뷰가 없거나 아직 계산 전이면 null */
	public BigDecimal get() {
		return value;
	}
}
