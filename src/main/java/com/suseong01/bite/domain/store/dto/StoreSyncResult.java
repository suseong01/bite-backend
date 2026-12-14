package com.suseong01.bite.domain.store.dto;

import lombok.Builder;

/**
 * 가게 동기화 건수 집계. FUNC-STORE-001
 * 배치 이력({@code batch_job_history})의 처리·실패 건수 기록은 호출하는 쪽(admin)이 한다.
 *
 * @param processed 반영한 건수(신규 + 수정, 폐업 포함)
 * @param inserted 신규 INSERT 건수
 * @param updated 수정 UPDATE 건수(폐업 전이 포함)
 * @param closed 이번에 영업 → 폐업으로 바뀐 건수
 * @param failed 실패 건수
 * @param skipped 동기화 대상이 아니라 건너뛴 건수(실패 아님)
 */
@Builder
public record StoreSyncResult(int processed, int inserted, int updated, int closed, int failed, int skipped) {

}
