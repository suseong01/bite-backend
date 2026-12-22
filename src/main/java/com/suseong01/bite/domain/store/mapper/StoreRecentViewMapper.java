package com.suseong01.bite.domain.store.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.suseong01.bite.domain.store.dto.StoreRecentViewRow;

/**
 * 최근 본 가게(recent_view) 저장·조회. FUNC-STORE-008, FUNC-STORE-016
 * (회원, 가게)가 PK 라 같은 가게를 다시 보면 한 줄만 남고 시각만 갱신된다.
 */
@Mapper
public interface StoreRecentViewMapper {

	/** (회원, 가게)를 넣거나, 이미 있으면 본 시각을 지금으로 갱신한다 */
	void upsert(@Param("memberId") Long memberId, @Param("storeId") Long storeId);

	/**
	 * 회원별 최신 {@code keep} 개만 남기고 나머지를 지운다. 본 시각이 같으면 방금 본 가게({@code storeId})를 먼저 남긴다.
	 *
	 * @return 지운 행 수
	 */
	int deleteOlderThanLatest(@Param("memberId") Long memberId, @Param("storeId") Long storeId,
		@Param("keep") int keep);

	/** 회원이 최근 본 가게를 최신순으로 {@code limit} 개까지 */
	List<StoreRecentViewRow> findRecent(@Param("memberId") Long memberId, @Param("limit") int limit);

	/** 회원의 최근 본 가게 수 */
	int countByMember(@Param("memberId") Long memberId);

}
