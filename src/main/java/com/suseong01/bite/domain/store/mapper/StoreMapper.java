package com.suseong01.bite.domain.store.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.suseong01.bite.domain.store.dto.StoreLocation;

/**
 * store 테이블 단건 조회. FUNC-REVIEW-002
 */
@Mapper
public interface StoreMapper {

	/** 가게의 상태와 좌표. 없는 가게면 {@code null} */
	StoreLocation findLocation(@Param("storeId") Long storeId);

}
