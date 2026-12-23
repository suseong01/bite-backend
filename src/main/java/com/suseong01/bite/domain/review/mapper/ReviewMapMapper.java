package com.suseong01.bite.domain.review.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.suseong01.bite.domain.review.dto.ReviewMapArea;
import com.suseong01.bite.domain.review.dto.ReviewMapFilter;
import com.suseong01.bite.domain.review.dto.ReviewMapPinRow;
import com.suseong01.bite.domain.review.dto.ReviewMapStoreRow;
import com.suseong01.bite.domain.review.dto.ReviewMapSummary;

/**
 * 내 리뷰 지도 조회. FUNC-MYP-006·008·010
 * 지도 쿼리 셋은 같은 대상 조건(본인, 공개 리뷰, 좌표 있는 가게, 필터)을 쓴다.
 */
@Mapper
public interface ReviewMapMapper {

	/** 평점 높은 순, 같으면 storeId 내림차순. 가게당 리뷰 1건이라 행이 곧 가게다 */
	List<ReviewMapStoreRow> findStores(@Param("filter") ReviewMapFilter filter);

	/** 작성 최신순, 같으면 reviewId 내림차순 */
	List<ReviewMapPinRow> findPins(@Param("filter") ReviewMapFilter filter, @Param("area") ReviewMapArea area,
		@Param("limit") int limit);

	/** @param regionId 하위 지역 포함. null 이면 전체 */
	ReviewMapSummary summarize(@Param("filter") ReviewMapFilter filter, @Param("regionId") Integer regionId);

}
