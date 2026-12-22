package com.suseong01.bite.domain.ranking.dto;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 동네 조회 입력을 검증할 때 읽는 지역 한 곳(MyBatis 매핑, region). FUNC-RANKING-003
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class RankingRegionRow {

	private String name;
	/** COUNTRY, SIDO, SIGUNGU */
	private String level;
	/** 이 지역이 속한 시도 이름. 전국이면 null */
	private String sidoName;

}
