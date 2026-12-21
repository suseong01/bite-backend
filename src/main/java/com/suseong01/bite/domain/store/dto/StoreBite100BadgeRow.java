package com.suseong01.bite.domain.store.dto;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 가게의 BITE 100 선정 배지 한 행(MyBatis 매핑). FUNC-STORE-004
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class StoreBite100BadgeRow {

	private Long storeId;
	private int awardYear;
	private String regionName;
	private String categoryName;
	private int consecutiveYears;

}
