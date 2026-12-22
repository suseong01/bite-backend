package com.suseong01.bite.domain.ranking.dto;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 트렌드 키워드 후보의 지역별 리뷰 수(MyBatis 매핑). FUNC-RANKING-002
 * MENU 는 정규화한 이름(공백 제거·소문자) 기준으로 묶기 위해 원래 표기별로 읽고, THEME 은 테마 이름을 그대로 쓴다.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class RankingKeywordCountRow {

	private int regionId;
	private int sidoId;
	/** MENU 또는 THEME */
	private String keywordType;
	/** MENU 는 정규화한 이름, THEME 은 테마 이름 */
	private String normalized;
	/** 화면에 보여 줄 문구(MENU 는 원래 표기) */
	private String keyword;
	/** THEME 이면 theme.id, MENU 면 null */
	private Integer themeId;
	private int reviewCount;

}
