package com.suseong01.bite.domain.award.dto;

import java.time.OffsetDateTime;

import com.suseong01.bite.domain.store.dto.StoreCardResponse;

/**
 * 선정 명단의 항목. 순위는 주지 않는다. FUNC-AWARD-002, API-AWARD-003
 *
 * @param consecutiveYears 이 조합에서 연속 선정된 해 수(선정 시점에 고정)
 * @param selectedAt 선정 시각(+09:00)
 * @param store 가게 카드(현재 값)
 */
public record AwardSelectionResponse(int consecutiveYears, OffsetDateTime selectedAt, StoreCardResponse store) {

}
