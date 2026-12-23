package com.suseong01.bite.domain.store.dto;

import java.math.BigDecimal;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 저장 지도 핀 한 행(MyBatis 매핑). FUNC-MYP-004
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class StoreWishPinRow {

	private Long wishId;
	private Long storeId;
	private String name;
	private BigDecimal lat;
	private BigDecimal lng;
	private Integer categoryId;
	private StoreStatus status;
	private String reason;

}
