package com.suseong01.bite.domain.store.dto;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 일괄 분류 보고서에 쓰는 카테고리 ID·이름(MyBatis 매핑용). FUNC-COMMON-002
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class StoreSpecialtyCategoryName {

	private Integer id;
	private String name;

}
