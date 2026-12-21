package com.suseong01.bite.domain.store.dto;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 가게의 외부 수상 배지 한 행(MyBatis 매핑). FUNC-STORE-004
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class StoreAwardBadgeRow {

	private Long storeId;
	private StoreAwardType awardType;
	private String grade;
	private int awardYear;

}
