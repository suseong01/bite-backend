package com.suseong01.bite.domain.ranking.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * trend_keyword INSERT 값. FUNC-RANKING-002
 */
@Getter
@AllArgsConstructor
public class RankingKeywordInsertRow {

	private int regionId;
	private int rankNo;
	private String keywordType;
	private String keyword;
	private Integer themeId;
	private int reviewCount;

}
