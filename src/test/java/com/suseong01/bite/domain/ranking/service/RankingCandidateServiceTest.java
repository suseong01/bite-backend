package com.suseong01.bite.domain.ranking.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.suseong01.bite.domain.ranking.dto.RankingCandidateRow;
import com.suseong01.bite.domain.ranking.mapper.RankingMapper;

/**
 * 후보 선정이 설정 기준값을 쓰는지 확인한다. FUNC-RANKING-001 (AC-RANKING-001-04)
 */
class RankingCandidateServiceTest {

	@Test
	@DisplayName("AC-001-04: 설정한 기준값으로 후보를 조회한다")
	void usesConfiguredThresholds() {
		RankingMapper mapper = mock(RankingMapper.class);
		RankingCandidateRow row = new RankingCandidateRow(1L, 1, null, 20, 2, new BigDecimal("4.000"), 12);
		when(mapper.findCandidates(10, 8)).thenReturn(List.of(row));
		when(mapper.findCandidates(3, 2)).thenReturn(List.of());

		assertThat(new RankingCandidateService(mapper, new RankingProperties(10, 8)).findCandidates())
			.containsExactly(row);
		assertThat(new RankingCandidateService(mapper, new RankingProperties(3, 2)).findCandidates()).isEmpty();
		verify(mapper).findCandidates(3, 2);
	}
}
