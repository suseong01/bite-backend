package com.suseong01.bite.domain.award.facade;

import org.springframework.stereotype.Component;

import com.suseong01.bite.domain.award.dto.AwardSelectionResult;
import com.suseong01.bite.domain.award.service.AwardSelectionService;

import lombok.RequiredArgsConstructor;

/**
 * 다른 도메인(admin 배치)이 쓰는 award 도메인의 공개 진입점. 업무 규칙은 Service 에 있고 여기서는 전달만 한다.
 * 배치 이력 기록과 실행 시점 결정은 호출하는 쪽이 한다. FUNC-AWARD-001
 */
@Component
@RequiredArgsConstructor
public class AwardFacade {

	private final AwardSelectionService selectionService;

	/** 그 연도의 선정 결과가 이미 있는지 */
	public boolean isSelected(int year) {
		return selectionService.isSelected(year);
	}

	/** 최신 실시간 랭킹으로 선정한다 */
	public AwardSelectionResult select(int year) {
		return selectionService.select(year);
	}
}
