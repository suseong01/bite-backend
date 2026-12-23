package com.suseong01.bite.domain.common.dto;

import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * {@code region} 테이블 한 행 (MyBatis 매핑용). FUNC-COMMON-003
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CommonRegionRow {

	private Integer id;
	private String name;
	/** COUNTRY, SIDO, SIGUNGU */
	private String level;
	private Integer parentId;
	private Integer sortOrder;

	@Builder
	private CommonRegionRow(Integer id, String name, String level, Integer parentId, Integer sortOrder) {
		this.id = id;
		this.name = name;
		this.level = level;
		this.parentId = parentId;
		this.sortOrder = sortOrder;
	}
}
