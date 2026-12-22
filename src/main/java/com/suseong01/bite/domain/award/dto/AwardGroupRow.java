package com.suseong01.bite.domain.award.dto;

import lombok.Getter;
import lombok.Setter;

/**
 * 지역 × 분야 카드 조회 행. FUNC-AWARD-002
 */
@Getter
@Setter
public class AwardGroupRow {

	private Integer regionId;
	private String regionName;
	private Integer categoryId;
	private String categoryName;
	private int storeCount;

}
