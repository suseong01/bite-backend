package com.suseong01.bite.domain.store.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.suseong01.bite.domain.store.dto.StoreSearchHistoryRow;

/**
 * 최근 검색어({@code search_history}) 저장·조회·삭제. FUNC-STORE-004, FUNC-STORE-016
 */
@Mapper
public interface StoreSearchHistoryMapper {

	/** 같은 (회원, 검색어)가 있으면 검색 시각만 지금으로 갱신하고 없으면 새로 넣는다 */
	void upsert(@Param("memberId") Long memberId, @Param("keyword") String keyword);

	/** 회원의 검색 기록 중 최신 {@code keep} 개만 남기고 지운다 */
	void deleteOlderThanLatest(@Param("memberId") Long memberId, @Param("keep") int keep);

	/** 회원의 검색 기록을 최신순으로 {@code limit} 개까지 */
	List<StoreSearchHistoryRow> findRecent(@Param("memberId") Long memberId, @Param("limit") int limit);

	/** 회원 본인의 기록 하나를 지운다. 없거나 남의 기록이면 0 */
	int deleteByIdAndMember(@Param("historyId") Long historyId, @Param("memberId") Long memberId);

	/**
	 * 회원의 검색 기록을 모두 지운다.
	 *
	 * @return 지운 행 수
	 */
	int deleteAllByMember(@Param("memberId") Long memberId);

	/** 회원의 검색 기록 수(테스트·확인용) */
	int countByMember(@Param("memberId") Long memberId);
}
