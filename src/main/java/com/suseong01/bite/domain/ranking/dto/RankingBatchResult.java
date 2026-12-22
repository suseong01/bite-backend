package com.suseong01.bite.domain.ranking.dto;

/**
 * 랭킹 산출 배치의 실행 결과. 배치 이력(batch_job_history) 기록용. FUNC-RANKING-002
 *
 * @param processedCount 이번 실행에서 넣은 행 수(ranking + trend_keyword)
 * @param summary 이력 message 에 남길 요약
 */
public record RankingBatchResult(int processedCount, String summary) {

}
