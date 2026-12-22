package com.suseong01.bite.domain.store.dto;

import java.math.BigDecimal;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 지도 마커의 한 행(MyBatis 매핑). FUNC-STORE-006
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class StoreMapRow {

	private Long storeId;
	private String name;
	private BigDecimal lat;
	private BigDecimal lng;
	private int categoryId;
	private BigDecimal weightedScore;
	private boolean rankBadge;

}
