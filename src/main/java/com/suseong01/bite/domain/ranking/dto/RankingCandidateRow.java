package com.suseong01.bite.domain.ranking.dto;

import java.math.BigDecimal;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 랭킹 후보 한 곳(MyBatis 매핑, store ⨝ store_score ⨝ region). 테이블에 저장하지 않고 랭킹 산출의 입력으로만 쓴다.
 * FUNC-RANKING-001
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class RankingCandidateRow {

	private Long storeId;
	private int categoryId;
	/** 특화 카테고리. 없으면 null */
	private Integer specialtyCategoryId;
	/** 가게가 속한 지역(서울은 구, 그 외 시도) */
	private int regionId;
	/** regionId 가 속한 시도 id (regionId 가 시도면 같은 값) */
	private int sidoId;
	private BigDecimal weightedScore;
	private int reviewCount;

}
