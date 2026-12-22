package com.suseong01.bite.domain.store.dto;

import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;

/**
 * 리뷰 다수결로 정한 가게의 특화 카테고리(MyBatis 파라미터). FUNC-COMMON-002
 * categoryId 는 집계할 때의 기본 카테고리다. 그 사이 바뀌었으면 반영하지 않는다.
 */
@Getter
@AllArgsConstructor
@EqualsAndHashCode
@ToString
public class StoreSpecialtyCorrection {

	private Long storeId;
	private Integer categoryId;
	private Integer specialtyId;

}
