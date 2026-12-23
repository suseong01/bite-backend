package com.suseong01.bite.domain.award.dto;

import java.time.LocalDateTime;

import lombok.Getter;
import lombok.Setter;

/**
 * 선정 명단 조회 행. FUNC-AWARD-002
 */
@Getter
@Setter
public class AwardSelectionRow {

	private Long storeId;
	private int consecutiveYears;
	private LocalDateTime selectedAt;

}
