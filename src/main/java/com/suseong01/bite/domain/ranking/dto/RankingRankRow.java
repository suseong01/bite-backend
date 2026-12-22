package com.suseong01.bite.domain.ranking.dto;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 저장된 랭킹 한 줄(MyBatis 매핑, ranking). 가게 카드는 가게 ID 목록으로 따로 한 번에 읽어 붙인다. FUNC-RANKING-003
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class RankingRankRow {

	private int rankNo;
	private Long storeId;

}
