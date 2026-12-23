package com.suseong01.bite.domain.ranking.mapper;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.suseong01.bite.domain.ranking.dto.RankingAreaCandidateRow;
import com.suseong01.bite.domain.ranking.dto.RankingCandidateRow;
import com.suseong01.bite.domain.ranking.dto.RankingInsertRow;
import com.suseong01.bite.domain.ranking.dto.RankingKeywordCountRow;
import com.suseong01.bite.domain.ranking.dto.RankingKeywordInsertRow;
import com.suseong01.bite.domain.ranking.dto.RankingRankRow;
import com.suseong01.bite.domain.ranking.dto.RankingRegionRow;
import com.suseong01.bite.domain.ranking.dto.RankingTrendKeywordRow;
import com.suseong01.bite.domain.ranking.dto.RankingTrendRankRow;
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

	// ---------- 조회(FUNC-RANKING-003) ----------

	/** REALTIME 랭킹의 가장 최근 기준일. 랭킹이 한 번도 없으면 null */
	LocalDate findLatestRankingDate();

	/** 기준일보다 앞선 가장 최근 REALTIME 기준일. 없으면 null */
	LocalDate findPreviousRankingDate(@Param("date") LocalDate date);

	/** 기준일·지역·카테고리의 REALTIME 순위를 limit 위까지 순위 오름차순으로 */
	List<RankingRankRow> findRankings(@Param("date") LocalDate date, @Param("regionId") int regionId,
		@Param("categoryId") int categoryId, @Param("limit") int limit);

	/** 없는 지역이면 null */
	String findRegionName(@Param("regionId") int regionId);

	/** 지역의 이름·단계·소속 시도. 없는 지역이면 null */
	RankingRegionRow findRegion(@Param("regionId") int regionId);

	/**
	 * 시도 또는 시군구 안의 랭킹 후보를 가중 평점 → 리뷰 수 → 가게 ID 내림차순으로. 후보 조건은 {@link #findCandidates} 와 같다.
	 *
	 * @param categoryId 0 은 전체. 기본·특화 카테고리 모두 비교한다
	 */
	List<RankingAreaCandidateRow> findAreaCandidates(@Param("regionId") int regionId,
		@Param("categoryId") int categoryId, @Param("minReviewCount") int minReviewCount,
		@Param("minReviewerCount") int minReviewerCount);

	/** 카테고리(0 제외) 이름. 없으면 null */
	String findCategoryName(@Param("categoryId") int categoryId);

	/** 기준일에 시작한 RANKING 배치 중 성공한 것의 가장 늦은 완료 시각. 없으면 null */
	LocalDateTime findRankingFinishedAt(@Param("date") LocalDate date);

	// ---------- 트렌드 조회(FUNC-RANKING-010) ----------

	/** TREND 랭킹의 가장 최근 기준일. 없으면 null */
	LocalDate findLatestTrendDate();

	/** 기준일보다 앞선 가장 최근 TREND 기준일. 없으면 null */
	LocalDate findPreviousTrendDate(@Param("date") LocalDate date);

	/** 기준일·지역의 TREND 순위(최대 10개)를 순위 오름차순으로 */
	List<RankingTrendRankRow> findTrendRankings(@Param("date") LocalDate date, @Param("regionId") int regionId);

	/** 기준일·지역의 인기 키워드를 순위 오름차순으로 */
	List<RankingTrendKeywordRow> findTrendKeywords(@Param("date") LocalDate date, @Param("regionId") int regionId);
}
