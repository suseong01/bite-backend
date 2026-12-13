package com.suseong01.bite.domain.common.dto;

import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * {@code category} 테이블 한 행 (MyBatis 매핑용). FUNC-COMMON-001
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CommonCategoryRow {

	private Integer id;
	private String name;
	/** BASE 또는 SPECIALTY */
	private String kind;
	private Integer parentId;
	private Integer sortOrder;

	@Builder
	private CommonCategoryRow(Integer id, String name, String kind, Integer parentId, Integer sortOrder) {
		this.id = id;
		this.name = name;
		this.kind = kind;
		this.parentId = parentId;
		this.sortOrder = sortOrder;
	}
}
