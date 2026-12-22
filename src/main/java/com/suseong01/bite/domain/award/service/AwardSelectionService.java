package com.suseong01.bite.domain.award.service;

import java.time.LocalDate;
import java.time.LocalDateTime;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.suseong01.bite.domain.award.dto.AwardSelectionResult;
import com.suseong01.bite.domain.award.mapper.AwardMapper;

import lombok.RequiredArgsConstructor;

/**
 * BITE 100 선정. FUNC-AWARD-001
 * 최신 실시간 랭킹으로 선정 연도의 행을 만든다. 같은 연도를 다시 선정하지 않는 판단은 호출하는 쪽(admin)이 먼저 하고,
 * 동시에 실행돼도 uk_bite100 때문에 중복 저장되지 않는다.
 */
@Service
@RequiredArgsConstructor
public class AwardSelectionService {

	private final AwardMapper mapper;

	public boolean isSelected(int year) {
		return mapper.existsByYear(year);
	}

	@Transactional
	public AwardSelectionResult select(int year) {
		LocalDate rankingDate = mapper.findLatestRankingDate();
		if (rankingDate == null) {
			return new AwardSelectionResult(null, 0);
		}
		int count = mapper.insertSelections(year, rankingDate, LocalDateTime.now());
		return new AwardSelectionResult(rankingDate, count);
	}
}
