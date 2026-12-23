package com.suseong01.bite.domain.ranking.dto;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 동네 랭킹 후보 한 곳(MyBatis 매핑, store ⨝ store_score ⨝ region). 동네 이름은 주소에서 계산한다. FUNC-RANKING-003
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class RankingAreaCandidateRow {

	private Long storeId;
	/** 가게가 속한 시군구 region.id */
	private int regionId;
	private String jibunAddress;
	private String roadAddress;

}
