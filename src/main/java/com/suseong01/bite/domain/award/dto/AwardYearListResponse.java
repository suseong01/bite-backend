package com.suseong01.bite.domain.award.dto;

import java.util.List;

/**
 * 선정 결과가 있는 연도, 최신순. FUNC-AWARD-002, API-AWARD-001
 */
public record AwardYearListResponse(List<Integer> items) {

}
