package com.suseong01.bite.domain.review.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * 지역 묶음 하나. FUNC-MYP-010
 *
 * @param lat 묶인 가게 좌표의 평균
 */
public record ReviewMapCluster(Integer regionId, String regionName, BigDecimal lat, BigDecimal lng, int storeCount,
	BigDecimal avgRating, List<Store> stores) {

	public record Store(Long storeId, String name, BigDecimal myRating) {
	}
}
