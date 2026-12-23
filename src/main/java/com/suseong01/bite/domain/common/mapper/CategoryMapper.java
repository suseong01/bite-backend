package com.suseong01.bite.domain.common.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;

import com.suseong01.bite.domain.common.dto.CommonCategoryRow;

/**
 * category 조회 매퍼. FUNC-COMMON-001, API-COMMON-001
 */
@Mapper
public interface CategoryMapper {

	/** 기본·특화 카테고리 전체. 정렬은 sort_order, id 오름차순 */
	List<CommonCategoryRow> selectAll();
}
