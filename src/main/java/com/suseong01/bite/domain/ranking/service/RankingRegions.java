package com.suseong01.bite.domain.ranking.service;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * 가게 한 곳이 속하는 랭킹 지역 범위. FUNC-RANKING-002
 * 상위 지역은 하위 지역을 합산하므로 가게는 전국, 소속 시도, 자기 지역(서울은 구)에 모두 들어간다.
 */
final class RankingRegions {

	/** region.id = 1 은 전국 */
	static final int NATIONAL = 1;

	private RankingRegions() {
	}

	/** 전국 → 시도 → 가게 지역 순. 가게 지역이 시도 자체면 시도는 한 번만 담긴다 */
	static Set<Integer> scopesOf(int regionId, int sidoId) {
		Set<Integer> scopes = new LinkedHashSet<>();
		scopes.add(NATIONAL);
		scopes.add(sidoId);
		scopes.add(regionId);
		return scopes;
	}

}
