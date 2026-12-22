package com.suseong01.bite.domain.award.dto;

import java.util.List;

/**
 * 선정 연도의 지역 × 분야 카드 목록. FUNC-AWARD-002, API-AWARD-002
 */
public record AwardGroupListResponse(int year, List<Item> items) {

	public record Item(Region region, Category category, int count) {

	}

	public record Region(Integer regionId, String name) {

	}

	public record Category(Integer categoryId, String name) {

	}
}
