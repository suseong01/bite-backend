package com.suseong01.bite.domain.store.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.suseong01.bite.domain.store.dto.StoreSpecialtyCategoryName;
import com.suseong01.bite.domain.store.dto.StoreSpecialtyChange;
import com.suseong01.bite.domain.store.dto.StoreSpecialtyCorrection;
import com.suseong01.bite.domain.store.dto.StoreSpecialtyRow;

/**
 * {@code store.specialty_category_id} 일괄 분류·보정. FUNC-COMMON-002
 */
@Mapper
public interface StoreSpecialtyMapper {

	/** ID 가 afterId 보다 큰 가게를 ID 순으로 limit 개 읽는다 */
	List<StoreSpecialtyRow> findChunk(@Param("afterId") long afterId, @Param("limit") int limit);

	List<StoreSpecialtyCategoryName> findCategoryNames();

	/** 기본 카테고리·상호·기존 값이 읽은 그대로일 때만 바꾼다. 바꾼 행 수를 돌려준다 */
	int updateSpecialty(StoreSpecialtyChange change);

	/** 기본 카테고리가 같고 값이 분류 결과 그대로일 때만 이전 값으로 되돌린다 */
	int restoreSpecialty(StoreSpecialtyChange change);

	/** 기본 카테고리가 같고 값이 다를 때만 보정 값을 쓴다 */
	int correctSpecialty(StoreSpecialtyCorrection correction);

}
