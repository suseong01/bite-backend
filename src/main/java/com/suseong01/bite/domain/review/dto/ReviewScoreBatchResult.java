package com.suseong01.bite.domain.review.dto;

/**
 * 별점 가중치 배치 한 단계의 실행 결과. 배치 이력(batch_job_history) 기록용. FUNC-RANKING-006, FUNC-RANKING-007
 *
 * @param processedCount 이번 실행에서 계산해 저장한 행 수
 * @param summary 이력 message 에 남길 요약
 */
public record ReviewScoreBatchResult(int processedCount, String summary) {

}
