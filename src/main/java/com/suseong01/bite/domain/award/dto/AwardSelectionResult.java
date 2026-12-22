package com.suseong01.bite.domain.award.dto;

import java.time.LocalDate;

/**
 * BITE 100 선정 실행 결과. 배치 이력(batch_job_history) 기록용. FUNC-AWARD-001
 *
 * @param rankingDate 선정 기준일. 실시간 랭킹이 한 번도 없으면 null
 * @param selectedCount 넣은 행 수
 */
public record AwardSelectionResult(LocalDate rankingDate, int selectedCount) {

}
