package com.suseong01.bite.domain.ranking.mapper;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.suseong01.bite.domain.ranking.dto.RankingCandidateRow;
import com.suseong01.bite.domain.ranking.dto.RankingInsertRow;
import com.suseong01.bite.domain.ranking.dto.RankingKeywordCountRow;
import com.suseong01.bite.domain.ranking.dto.RankingKeywordInsertRow;
import com.suseong01.bite.domain.ranking.dto.RankingTrendStoreRow;

/**
 * 랭킹 산출 배치의 테이블(ranking, trend_keyword) 접근. FUNC-RANKING-001, FUNC-RANKING-002
 * 배치는 전체를 다시 계산하므로 목록을 한 번에 읽는다(가게 단위 N+1 없음).
 * store·store_score·region·review·review_menu·member·theme 는 읽기 전용 조인이다.
 */
@Mapper
public interface RankingMapper {

	/** FUNC-RANKING-001: 영업 중(휴업 포함) 가게 중 점수가 있고 리뷰 수·리뷰어 수 기준을 넘는 후보 */
	List<RankingCandidateRow> findCandidates(@Param("minReviewCount") int minReviewCount,
		@Param("minReviewerCount") int minReviewerCount);

	/** 기간(from 이상, to 미만) 안 반영 리뷰를 영업 중(휴업 포함) 가게별로 센다 */
	List<RankingTrendStoreRow> findTrendStoreCounts(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

	/** 기간 안 반영 리뷰의 메뉴별 리뷰 수. 가게 지역·정규화한 이름·원래 표기별 */
	List<RankingKeywordCountRow> findMenuKeywordCounts(@Param("from") LocalDateTime from,
		@Param("to") LocalDateTime to);

	/** 기간 안 반영 리뷰 중 활성 테마에 속한 가게의 테마별 리뷰 수. 가게 지역별 */
	List<RankingKeywordCountRow> findThemeKeywordCounts(@Param("from") LocalDateTime from,
		@Param("to") LocalDateTime to);

	void deleteRankingsByDate(@Param("date") LocalDate date);

	void deleteTrendKeywordsByDate(@Param("date") LocalDate date);

	void insertRankings(@Param("date") LocalDate date, @Param("rows") List<RankingInsertRow> rows);

	void insertTrendKeywords(@Param("date") LocalDate date, @Param("rows") List<RankingKeywordInsertRow> rows);

	/** 기준일보다 오래된 행 정리(7일치 보관) */
	void deleteRankingsBefore(@Param("date") LocalDate date);

	void deleteTrendKeywordsBefore(@Param("date") LocalDate date);

}
