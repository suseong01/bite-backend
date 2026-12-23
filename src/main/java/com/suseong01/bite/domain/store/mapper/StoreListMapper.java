package com.suseong01.bite.domain.store.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.suseong01.bite.domain.store.dto.StoreAwardBadgeRow;
import com.suseong01.bite.domain.store.dto.StoreBite100BadgeRow;
import com.suseong01.bite.domain.store.dto.StoreCardRow;
import com.suseong01.bite.domain.store.dto.StoreImageTarget;
import com.suseong01.bite.domain.store.dto.StoreListCondition;
import com.suseong01.bite.domain.store.dto.StoreRankingBadgeRow;
import com.suseong01.bite.domain.store.dto.StoreSuggestionRow;
import com.suseong01.bite.domain.store.dto.StoreThumbnailRow;

/**
 * 가게 목록·검색어 미리보기 조회. FUNC-STORE-004, FUNC-STORE-005
 * 목록 본문은 한 쿼리로 읽고, 썸네일·배지는 페이지에 담긴 가게 ID 목록으로 쿼리 하나씩만 읽는다(N+1 방지).
 * 이 쿼리들의 {@code storeIds} 는 비어 있으면 안 된다(빈 {@code IN ()} 은 SQL 오류). 호출하는 쪽이 빈 목록이면 부르지 않는다.
 * 폐업 가게는 항상 뺀다(OPEN·SUSPENDED 만).
 */
@Mapper
public interface StoreListMapper {

	/**
	 * 조건에 맞는 가게 한 페이지. 정렬 값이 같으면 storeId 내림차순이며,
	 * 평점 정렬에서 null(리뷰 없음)은 방향과 관계없이 맨 뒤다.
	 */
	List<StoreCardRow> findPage(@Param("condition") StoreListCondition condition);

	/** 가게 ID 목록의 카드 행. 목록과 달리 폐업 가게도 거르지 않는다. 없는 ID 는 행이 없다 */
	List<StoreCardRow> findCardsByIds(@Param("storeIds") List<Long> storeIds);

	/** {@link #findPage} 와 같은 조건의 전체 가게 수 */
	long count(@Param("condition") StoreListCondition condition);

	/** 가게들의 대표 사진 키(가장 최근 공개 리뷰의 첫 사진). 사진이 없는 가게는 행이 없다 */
	List<StoreThumbnailRow> findThumbnails(@Param("storeIds") List<Long> storeIds);

	/** 가게별 최신 공개 사진 키 최대 limit 장. 대표 사진과 같은 조건·정렬이라 첫 행이 대표 사진이다. 가게 ID·순서 순 */
	List<StoreThumbnailRow> findPhotoKeys(@Param("storeIds") List<Long> storeIds, @Param("limit") int limit);

	/** 가게들의 대표사진 값(저장된 TourAPI 사진과 조회 기록). FUNC-STORE-008 */
	List<StoreImageTarget> findImageTargets(@Param("storeIds") List<Long> storeIds);

	/** 가게들의 랭킹 배지. 최신 REALTIME 랭킹 Top100 에 든 가게만 가게당 한 행(가장 좋은 순위) */
	List<StoreRankingBadgeRow> findRankingBadges(@Param("storeIds") List<Long> storeIds);

	/** 가게들의 BITE 100 배지. 가게별 가장 최근 선정 연도의 선정만, 범위가 넓은 순 */
	List<StoreBite100BadgeRow> findBite100Badges(@Param("storeIds") List<Long> storeIds);

	/** 가게들의 외부 수상. 가게별 최근 연도 순 */
	List<StoreAwardBadgeRow> findAwards(@Param("storeIds") List<Long> storeIds);

	/**
	 * 이름에 검색어가 들어간 영업 중(휴업 포함) 가게. 이름이 검색어로 시작하는 가게 먼저, 그다음 리뷰 수 많은 순, storeId 내림차순.
	 *
	 * @param keywordPattern LIKE 특수문자를 {@code !} 로 이스케이프한 검색어
	 */
	List<StoreSuggestionRow> suggest(@Param("keywordPattern") String keywordPattern, @Param("limit") int limit);
}
