package com.suseong01.bite.domain.store.mapper;

import java.util.List;
import java.util.Optional;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.suseong01.bite.domain.store.dto.StoreListSortDirection;
import com.suseong01.bite.domain.store.dto.StoreWishInsertRow;
import com.suseong01.bite.domain.store.dto.StoreWishListRow;
import com.suseong01.bite.domain.store.dto.StoreWishPinRow;
import com.suseong01.bite.domain.store.dto.StoreWishRow;
import com.suseong01.bite.domain.store.dto.StoreWishSortField;

/**
 * 가고 싶은 곳(wish). 모든 조회·수정은 회원 ID 조건으로 본인 것만 다룬다. FUNC-MYP-001~004
 */
@Mapper
public interface StoreWishMapper {

	/** 같은 회원·가게가 이미 있으면 {@link org.springframework.dao.DuplicateKeyException} */
	void insert(StoreWishInsertRow row);

	Optional<StoreWishRow> findByIdAndMember(@Param("wishId") Long wishId, @Param("memberId") Long memberId);

	/** {@code keyword} 가 있으면 가게 이름에 그 글자가 든 저장만 */
	List<StoreWishListRow> findPage(@Param("memberId") Long memberId, @Param("categoryId") Integer categoryId,
		@Param("keyword") String keyword, @Param("sortField") StoreWishSortField sortField,
		@Param("sortDirection") StoreListSortDirection sortDirection, @Param("offset") long offset,
		@Param("size") int size);

	/** {@link #findPage} 와 같은 조건의 건수 */
	long count(@Param("memberId") Long memberId, @Param("categoryId") Integer categoryId,
		@Param("keyword") String keyword);

	/** 조건에 맞은 행 수. 값이 같아도 1 이다 */
	int updateReason(@Param("wishId") Long wishId, @Param("memberId") Long memberId, @Param("reason") String reason);

	int delete(@Param("wishId") Long wishId, @Param("memberId") Long memberId);

	/** 좌표가 있는({@code geocode_status = OK}) 저장 가게의 핀. 저장 최신순 */
	List<StoreWishPinRow> findPins(@Param("memberId") Long memberId, @Param("categoryId") Integer categoryId);

	/** {@link #findPins} 에서 좌표가 없어 빠진 저장 가게 수 */
	long countWithoutCoordinates(@Param("memberId") Long memberId, @Param("categoryId") Integer categoryId);

}
