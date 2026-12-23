package com.suseong01.bite.domain.store.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

/**
 * 특화 카테고리 변경 한 건(MyBatis 파라미터). FUNC-COMMON-002
 * 읽은 뒤 기본 카테고리·상호·기존 값이 바뀌었으면 반영하지 않으려고 함께 담는다.
 */
@Getter
@AllArgsConstructor
@Builder
public class StoreSpecialtyChange {

	private Long storeId;
	private Integer categoryId;
	private String name;
	private Integer previousId;
	private Integer specialtyId;

}
