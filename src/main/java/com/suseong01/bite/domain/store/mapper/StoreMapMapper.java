package com.suseong01.bite.domain.store.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.suseong01.bite.domain.store.dto.StoreMapCondition;
import com.suseong01.bite.domain.store.dto.StoreMapRow;
import com.suseong01.bite.domain.store.dto.StoreNearbyCondition;
import com.suseong01.bite.domain.store.dto.StoreNearbyRow;

/**
 * 지도 범위·내 주변 조회. FUNC-STORE-006, FUNC-STORE-007
 * 둘 다 폐업이 아니고(OPEN·SUSPENDED) 좌표가 있는(geocode_status=OK) 가게만 읽는다.
 */
@Mapper
public interface StoreMapMapper {

	/** 사각형 안 가게를 평점 높은 순(null 은 뒤), 같으면 storeId 내림차순으로 {@code limit + 1}개까지 */
	List<StoreMapRow> findInBounds(@Param("condition") StoreMapCondition condition);

	/** 반경 안 가게 한 페이지. 거리(m, 반올림) 오름차순, 같으면 storeId 내림차순 */
	List<StoreNearbyRow> findNearby(@Param("condition") StoreNearbyCondition condition);

	/** {@link #findNearby} 와 같은 조건의 전체 가게 수 */
	long countNearby(@Param("condition") StoreNearbyCondition condition);
}
