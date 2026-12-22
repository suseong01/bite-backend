package com.suseong01.bite.domain.myp.mapper;

import java.util.List;
import java.util.Optional;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.suseong01.bite.domain.myp.dto.MypWishListStoreRow;

/**
 * 저장 목록에 담긴 가게 조회·담기·빼기. FUNC-MYP-012
 * wish·store 등 다른 도메인 테이블은 읽기만 한다(INSERT·UPDATE·DELETE 는 wish_list_item 에만).
 * 호출하는 쪽이 목록 소유자를 먼저 확인한다.
 */
@Mapper
public interface MypWishListStoreMapper {

	/** 목록에 담긴 가게 한 페이지. 담은 시각 최근 순, 같으면 wish_id 내림차순. 가게·사진·점수는 한 쿼리로 읽는다(N+1 방지) */
	List<MypWishListStoreRow> findPage(@Param("listId") Long listId, @Param("categoryId") Integer categoryId,
		@Param("keyword") String keyword, @Param("offset") long offset, @Param("size") int size);

	/** {@link #findPage} 와 같은 조건의 전체 가게 수 */
	long countFiltered(@Param("listId") Long listId, @Param("categoryId") Integer categoryId,
		@Param("keyword") String keyword);

	/** 내가 저장(wish)한 가게의 wish ID. 저장하지 않았거나 없는 가게면 빈 값 */
	Optional<Long> findWishId(@Param("memberId") Long memberId, @Param("storeId") Long storeId);

	/** 목록에 담는다. 이미 담겨 있으면 아무 일도 하지 않는다(INSERT IGNORE). 새로 담았으면 1, 아니면 0 */
	int insertItem(@Param("listId") Long listId, @Param("wishId") Long wishId);

	/** 목록에서 가게를 뺀다. 담겨 있지 않으면 0. wish 는 그대로다 */
	int deleteItem(@Param("listId") Long listId, @Param("memberId") Long memberId, @Param("storeId") Long storeId);

}
