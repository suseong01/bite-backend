package com.suseong01.bite.domain.ranking.dto;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 저장된 인기 키워드 한 줄(MyBatis 매핑, trend_keyword). FUNC-RANKING-010
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class RankingTrendKeywordRow {

	private int rankNo;
	/** MENU, THEME */
	private String keywordType;
	private String keyword;
	/** MENU 면 null */
	private Integer themeId;
	private int reviewCount;

}
