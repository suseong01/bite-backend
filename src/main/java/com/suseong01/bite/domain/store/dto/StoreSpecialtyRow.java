package com.suseong01.bite.domain.store.dto;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 특화 카테고리 일괄 분류가 읽는 가게 행(MyBatis 매핑용). FUNC-COMMON-002
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class StoreSpecialtyRow {

	private Long id;
	private String sourceKey;
	private String name;
	private Integer categoryId;
	private Integer specialtyCategoryId;

}
