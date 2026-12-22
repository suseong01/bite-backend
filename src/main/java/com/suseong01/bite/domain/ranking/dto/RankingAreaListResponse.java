package com.suseong01.bite.domain.ranking.dto;

import java.util.List;

/**
 * 동네 목록 조회 응답. FUNC-RANKING-003, API-RANKING-003
 *
 * @param items 가게 수 내림차순. 후보가 없으면 빈 목록
 */
public record RankingAreaListResponse(List<Item> items) {

	/**
	 * @param regionId 동네가 속한 시군구 region.id. 동네 랭킹 조회에 그대로 넘긴다
	 * @param storeCount 랭킹 후보 가게 수
	 */
	public record Item(int regionId, String areaName, int storeCount) {

	}
}
