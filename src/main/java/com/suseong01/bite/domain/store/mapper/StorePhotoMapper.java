package com.suseong01.bite.domain.store.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.suseong01.bite.domain.store.dto.StorePhotoCondition;
import com.suseong01.bite.domain.store.dto.StorePhotoRow;

/**
 * 가게 사진 더보기 조회(가게 상세의 대표 사진 10장도 같은 쿼리를 쓴다). FUNC-STORE-017, FUNC-STORE-008
 * 사진은 가게의 공개 리뷰(VISIBLE, 작성자 ACTIVE)에 연결된 것만 읽는다. 폐업 가게도 조회된다.
 */
@Mapper
public interface StorePhotoMapper {

	/**
	 * 가게의 공개 리뷰 사진 한 페이지. 리뷰 작성 시각 내림차순, 리뷰 안 순서 오름차순이며
	 * 가게 카드의 대표 사진(thumbnailUrl)과 같은 정렬이라 첫 행이 대표 사진이다.
	 */
	List<StorePhotoRow> findPhotos(@Param("condition") StorePhotoCondition condition);

	/** {@link #findPhotos} 와 같은 조건의 전체 사진 수(page·size 는 쓰지 않는다) */
	long countPhotos(@Param("condition") StorePhotoCondition condition);

}
