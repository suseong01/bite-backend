package com.suseong01.bite.domain.ranking.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import com.suseong01.bite.domain.ranking.dto.RankingBatchResult;
import com.suseong01.bite.domain.ranking.dto.RankingCandidateRow;
import com.suseong01.bite.domain.ranking.dto.RankingKeywordCountRow;
import com.suseong01.bite.domain.ranking.dto.RankingTrendStoreRow;
import com.suseong01.bite.domain.ranking.mapper.RankingMapper;

/**
 * 랭킹 산출 배치의 실행 순서와 기준일 처리. FUNC-RANKING-002 (AC-RANKING-002-06·07·08)
 */
class RankingServiceTest {

	private static final LocalDate TODAY = LocalDate.of(2026, 12, 22);

	private RankingMapper mapper;
	private RankingCandidateService candidateService;
	private RankingService service;

	@BeforeEach
	void setUp() {
		mapper = mock(RankingMapper.class);
		candidateService = mock(RankingCandidateService.class);
		service = new RankingService(candidateService, new RankingCalculator(), new RankingKeywordCalculator(),
			mapper);
		when(candidateService.findCandidates()).thenReturn(List.of());
		when(mapper.findTrendStoreCounts(any(), any())).thenReturn(List.of());
		when(mapper.findMenuKeywordCounts(any(), any())).thenReturn(List.of());
		when(mapper.findThemeKeywordCounts(any(), any())).thenReturn(List.of());
	}

	private static RankingCandidateRow candidate(long id) {
		return new RankingCandidateRow(id, 1, null, 20, 2, new BigDecimal("4.000"), 12);
	}

	@Test
	@DisplayName("AC-002-06: 기준일 행을 먼저 지우고 넣는다")
	void deletesTodayBeforeInserting() {
		when(candidateService.findCandidates()).thenReturn(List.of(candidate(1)));

		service.runFor(TODAY);

		InOrder order = inOrder(mapper);
		order.verify(mapper).deleteRankingsByDate(TODAY);
		order.verify(mapper).deleteTrendKeywordsByDate(TODAY);
		order.verify(mapper).insertRankings(eq(TODAY), anyList());
	}

	@Test
	@DisplayName("AC-002-08: 기준일 7일 전보다 오래된 행을 지운다")
	void deletesRowsOlderThanSevenDays() {
		service.runFor(TODAY);

		verify(mapper).deleteRankingsBefore(LocalDate.of(2026, 12, 15));
		verify(mapper).deleteTrendKeywordsBefore(LocalDate.of(2026, 12, 15));
	}

	@Test
	@DisplayName("트렌드·키워드 집계 기간은 기준일 7일 전 00:00 이상, 기준일 00:00 미만이다")
	void usesSevenDayWindow() {
		service.runFor(TODAY);

		verify(mapper).findTrendStoreCounts(LocalDateTime.of(2026, 12, 15, 0, 0), LocalDateTime.of(2026, 12, 22, 0, 0));
		verify(mapper).findMenuKeywordCounts(LocalDateTime.of(2026, 12, 15, 0, 0), LocalDateTime.of(2026, 12, 22, 0, 0));
		verify(mapper).findThemeKeywordCounts(LocalDateTime.of(2026, 12, 15, 0, 0),
			LocalDateTime.of(2026, 12, 22, 0, 0));
	}

	@Test
	@DisplayName("AC-001-05: 후보가 0개여도 실패하지 않고 넣을 행이 없다")
	void noCandidatesSucceeds() {
		RankingBatchResult result = service.runFor(TODAY);

		assertThat(result.processedCount()).isZero();
		verify(mapper, never()).insertRankings(any(), anyList());
		verify(mapper, never()).insertTrendKeywords(any(), anyList());
	}

	@Test
	@DisplayName("넣은 행 수와 요약을 돌려준다")
	void returnsCountsAndSummary() {
		when(candidateService.findCandidates()).thenReturn(List.of(candidate(1), candidate(2)));
		when(mapper.findTrendStoreCounts(any(), any()))
			.thenReturn(List.of(new RankingTrendStoreRow(1L, 20, 2, 4, new BigDecimal("4.000"))));
		when(mapper.findMenuKeywordCounts(any(), any()))
			.thenReturn(List.of(new RankingKeywordCountRow(20, 2, "MENU", "라멘", "라멘", null, 3)));

		RankingBatchResult result = service.runFor(TODAY);

		// 후보 2곳 × (전국·서울·강남) × (전체·기본 카테고리) = 12행, 트렌드 3행(전국·서울·강남), 키워드 3행
		assertThat(result.processedCount()).isEqualTo(12 + 3 + 3);
		assertThat(result.summary()).isEqualTo("후보 2곳, 랭킹 12행, 트렌드 3행, 키워드 3행");
	}

	@Test
	@DisplayName("행이 많으면 1000행씩 나눠 넣는다")
	void insertsInChunks() {
		List<RankingCandidateRow> many = new ArrayList<>();
		for (int i = 1; i <= 600; i++) {
			many.add(new RankingCandidateRow((long)i, 1, null, 20 + i, 2, new BigDecimal("4.000"), 12));
		}
		when(candidateService.findCandidates()).thenReturn(many);

		service.runFor(TODAY);

		// 시군구 600곳 × 2조합 = 1200행 + 서울·전국의 상위 100개씩 2조합 × 2지역 = 400행 → 1000행씩 2번
		verify(mapper, times(2)).insertRankings(eq(TODAY), anyList());
	}

	@Test
	@DisplayName("AC-002-07: 처리 중 예외가 나면 그대로 던져 트랜잭션이 되돌아가고 오래된 행 정리는 하지 않는다")
	void failurePropagatesAndSkipsCleanup() {
		when(candidateService.findCandidates()).thenReturn(List.of(candidate(1)));
		when(mapper.findMenuKeywordCounts(any(), any())).thenThrow(new IllegalStateException("boom"));

		assertThatThrownBy(() -> service.runFor(TODAY)).isInstanceOf(IllegalStateException.class);

		verify(mapper, never()).insertRankings(any(), anyList());
		verify(mapper, never()).deleteRankingsBefore(any());
	}
}
