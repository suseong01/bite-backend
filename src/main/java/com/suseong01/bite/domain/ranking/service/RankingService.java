package com.suseong01.bite.domain.ranking.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.suseong01.bite.domain.ranking.dto.RankingBatchResult;
import com.suseong01.bite.domain.ranking.dto.RankingCandidateRow;
import com.suseong01.bite.domain.ranking.dto.RankingInsertRow;
import com.suseong01.bite.domain.ranking.dto.RankingKeywordInsertRow;
import com.suseong01.bite.domain.ranking.mapper.RankingMapper;

import lombok.RequiredArgsConstructor;

/**
 * 랭킹 산출 배치. FUNC-RANKING-002
 * 기준일(실행일, KST)의 REALTIME·TREND 랭킹과 트렌드 키워드를 새로 넣고 7일보다 오래된 행을 지운다.
 * 전체가 한 트랜잭션이라 중간에 실패하면 이번 실행이 바꾼 것은 모두 되돌아가고, 조회는 직전 기준일 데이터를 계속 쓴다.
 * 같은 날 다시 실행하면 먼저 그날 행을 지우므로 결과가 겹치지 않는다. 원본 테이블은 바꾸지 않는다.
 */
@Service
@RequiredArgsConstructor
public class RankingService {

	private static final ZoneId KST = ZoneId.of("Asia/Seoul");
	/** 트렌드·키워드 집계 기간과 랭킹 보관 기간(일) */
	private static final int PERIOD_DAYS = 7;
	private static final int CHUNK_SIZE = 1000;

	private final RankingCandidateService candidateService;
	private final RankingCalculator calculator;
	private final RankingKeywordCalculator keywordCalculator;
	private final RankingMapper mapper;

	@Transactional
	public RankingBatchResult run() {
		return runFor(LocalDate.now(KST));
	}

	/** 기준일을 정해 실행한다. 트랜잭션은 {@link #run()} 이 연다 */
	RankingBatchResult runFor(LocalDate date) {
		mapper.deleteRankingsByDate(date);
		mapper.deleteTrendKeywordsByDate(date);

		List<RankingCandidateRow> candidates = candidateService.findCandidates();
		List<RankingInsertRow> realtime = calculator.realtime(candidates);

		LocalDateTime from = date.minusDays(PERIOD_DAYS).atStartOfDay();
		LocalDateTime to = date.atStartOfDay();
		List<RankingInsertRow> trend = calculator.trend(mapper.findTrendStoreCounts(from, to));
		List<RankingKeywordInsertRow> keywords = keywordCalculator.calculate(mapper.findMenuKeywordCounts(from, to),
			mapper.findThemeKeywordCounts(from, to));

		insertInChunks(realtime, chunk -> mapper.insertRankings(date, chunk));
		insertInChunks(trend, chunk -> mapper.insertRankings(date, chunk));
		insertInChunks(keywords, chunk -> mapper.insertTrendKeywords(date, chunk));

		LocalDate keepFrom = date.minusDays(PERIOD_DAYS);
		mapper.deleteRankingsBefore(keepFrom);
		mapper.deleteTrendKeywordsBefore(keepFrom);

		int processed = realtime.size() + trend.size() + keywords.size();
		return new RankingBatchResult(processed, "후보 %d곳, 랭킹 %d행, 트렌드 %d행, 키워드 %d행".formatted(candidates.size(),
			realtime.size(), trend.size(), keywords.size()));
	}

	private <T> void insertInChunks(List<T> rows, Consumer<List<T>> insert) {
		for (int from = 0; from < rows.size(); from += CHUNK_SIZE) {
			insert.accept(new ArrayList<>(rows.subList(from, Math.min(rows.size(), from + CHUNK_SIZE))));
		}
	}
}
