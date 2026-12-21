package com.suseong01.bite.domain.store.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.suseong01.bite.domain.store.dto.StoreDetailRow;
import com.suseong01.bite.domain.store.dto.StoreMyRow;

/**
 * 가게 상세 조회. FUNC-STORE-008
 * 기본 정보·평점 요약은 한 쿼리, 로그인 회원의 찜·리뷰 상태는 쿼리 하나로 읽는다. 폐업 가게도 조회된다.
 * 사진은 {@link StorePhotoMapper}, 배지는 {@link StoreListMapper} 의 배지 쿼리를 쓴다.
 */
@Mapper
public interface StoreDetailMapper {

	/** 가게 한 곳의 기본 정보와 평점 요약. 없는 가게면 {@code null} */
	StoreDetailRow findDetail(@Param("storeId") Long storeId);

	/**
	 * 회원의 이 가게 찜·리뷰 ID. 찜도 리뷰도 없으면 {@code null} 이다
	 * (MyBatis 는 모든 컬럼이 NULL 인 행을 객체로 만들지 않는다). 하나만 있으면 없는 쪽 ID 만 null 이다.
	 */
	StoreMyRow findMy(@Param("memberId") Long memberId, @Param("storeId") Long storeId);

}
