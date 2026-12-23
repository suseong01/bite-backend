package com.suseong01.bite.domain.award.mapper;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.suseong01.bite.domain.award.dto.AwardGroupRow;
import com.suseong01.bite.domain.award.dto.AwardSelectionRow;

/**
 * bite100_award 테이블 접근. ranking·store·region·category 는 읽기 전용 조인이다. FUNC-AWARD-001, FUNC-AWARD-002
 */
@Mapper
public interface AwardMapper {

	/** 실시간 랭킹의 가장 최근 기준일. 없으면 null */
	LocalDate findLatestRankingDate();

	boolean existsByYear(@Param("year") int year);

	/**
	 * 기준일 랭킹의 조합별 100위까지(폐업 가게 제외)를 선정 행으로 넣는다. 한 문장이라 전부 저장되거나 전부 취소된다.
	 *
	 * @return 넣은 행 수
	 */
	int insertSelections(@Param("year") int year, @Param("rankingDate") LocalDate rankingDate,
		@Param("selectedAt") LocalDateTime selectedAt);

	/** 선정 연도, 최신순 */
	List<Integer> findYears();

	/** regionId·categoryId 는 null 이면 거르지 않는다 */
	List<AwardGroupRow> findGroups(@Param("year") int year, @Param("regionId") Integer regionId,
		@Param("categoryId") Integer categoryId);

	/** 가게 이름순(같으면 가게 ID 내림차순) */
	List<AwardSelectionRow> findSelections(@Param("year") int year, @Param("regionId") int regionId,
		@Param("categoryId") int categoryId, @Param("size") int size, @Param("offset") long offset);

	long countSelections(@Param("year") int year, @Param("regionId") int regionId,
		@Param("categoryId") int categoryId);
}
