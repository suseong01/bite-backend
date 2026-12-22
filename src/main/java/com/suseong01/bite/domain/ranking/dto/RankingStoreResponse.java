package com.suseong01.bite.domain.ranking.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import com.suseong01.bite.domain.store.dto.StoreCardResponse;

/**
 * 랭킹 항목의 가게: 가게 카드(storeCard)에 사진 목록을 더한다. JSON 에서는 카드 필드와 thumbnailUrls 가 같은 객체에 놓인다.
 * FUNC-RANKING-003, API-RANKING-001
 *
 * @param thumbnailUrls 최신 공개 사진 URL(최대 5장). 첫 장은 thumbnailUrl 과 같다. 사진이 없으면 빈 목록
 */
public record RankingStoreResponse(@JsonUnwrapped StoreCardResponse card, List<String> thumbnailUrls) {
}
