package com.suseong01.bite.domain.common.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;

import com.suseong01.bite.domain.common.dto.CommonRegionRow;

/**
 * region 조회 매퍼. FUNC-COMMON-003, API-COMMON-002
 */
@Mapper
public interface RegionMapper {

	/** 전국·시도·시군구 전체 */
	List<CommonRegionRow> selectAll();
}
