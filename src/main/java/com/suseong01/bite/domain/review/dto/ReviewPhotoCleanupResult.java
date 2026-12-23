package com.suseong01.bite.domain.review.dto;

/**
 * 미연결 사진 정리 배치의 실행 결과. 배치 이력(batch_job_history) 기록용. FUNC-REVIEW-002
 *
 * @param processedCount S3 객체와 행을 모두 지운 사진 수
 * @param failedCount    지우지 못해 행을 남겨 둔 사진 수(다음 배치에서 다시 시도한다)
 */
public record ReviewPhotoCleanupResult(int processedCount, int failedCount) {

}
