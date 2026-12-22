package com.suseong01.bite.domain.store.dto;

import java.math.BigDecimal;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 가게 목록의 한 행(MyBatis 매핑). 썸네일·배지는 가게 ID 목록으로 따로 한 번에 조회해 붙인다(N+1 방지). FUNC-STORE-004
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class StoreCardRow {

	private Long storeId;
	private String name;
	private String categoryName;
	private String specialtyName;
	private String regionName;
	private String roadAddress;
	private String jibunAddress;
	private BigDecimal weightedScore;
	private int reviewCount;
	private StoreStatus status;

}
