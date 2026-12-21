package com.suseong01.bite.domain.store.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 최근 검색어({@code search_history}) 저장. FUNC-STORE-004
 */
@Mapper
public interface StoreSearchHistoryMapper {

	/** 같은 (회원, 검색어)가 있으면 검색 시각만 지금으로 갱신하고 없으면 새로 넣는다 */
	void upsert(@Param("memberId") Long memberId, @Param("keyword") String keyword);

	/** 회원의 검색 기록 중 최신 {@code keep} 개만 남기고 지운다 */
	void deleteOlderThanLatest(@Param("memberId") Long memberId, @Param("keep") int keep);

	/** 회원의 검색 기록 수(테스트·확인용) */
	int countByMember(@Param("memberId") Long memberId);
}
