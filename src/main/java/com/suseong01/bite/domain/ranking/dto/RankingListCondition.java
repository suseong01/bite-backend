package com.suseong01.bite.domain.ranking.dto;

/**
 * 랭킹 조회 조건. 검증을 마친 값과 그때 확인한 지역·카테고리 이름. FUNC-RANKING-003
 *
 * @param categoryId 0 은 전체
 * @param limit 10 또는 100
 */
public record RankingListCondition(int regionId, String regionName, int categoryId, String categoryName, int limit) {

}
