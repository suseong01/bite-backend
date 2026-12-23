package com.suseong01.bite.domain.myp.mapper;

import java.util.List;
import java.util.Optional;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.suseong01.bite.domain.myp.dto.MypWishListInsertRow;
import com.suseong01.bite.domain.myp.dto.MypWishListRow;
import com.suseong01.bite.domain.myp.dto.MypWishListThumbnailRow;

/**
 * 저장 목록(wish_list·wish_list_item) 조회·변경. FUNC-MYP-012
 * 소유 확인은 모두 SQL 의 {@code member_id} 조건으로 한다. wish·review_photo 등 다른 도메인 테이블은 읽기만 한다.
 */
@Mapper
public interface MypWishListMapper {

	/**
	 * 목록을 만든다. 같은 회원에게 같은 이름이 있으면 UNIQUE 위반으로 DuplicateKeyException 이 난다.
	 * 생성된 id 는 {@code row.id} 에 채워진다.
	 */
	int insert(MypWishListInsertRow row);

	/** 내 목록 한 건과 담긴 가게 수. 없거나 남의 목록이면 빈 값 */
	Optional<MypWishListRow> findByIdAndMember(@Param("listId") Long listId, @Param("memberId") Long memberId);

	/** 내 목록 전체와 담긴 가게 수(한 번의 쿼리). 만든 시각 최근 순, 같으면 id 내림차순 */
	List<MypWishListRow> findAllByMember(@Param("memberId") Long memberId);

	/**
	 * 내 모든 목록의 대표 사진. 목록마다 담은 시각 최근 순으로 가게별 최신 공개 리뷰 사진 1장씩, 최대 4장이다.
	 * 사진 없는 가게는 건너뛴다. 목록 ID, 순서 순으로 정렬해 돌려준다.
	 */
	List<MypWishListThumbnailRow> findThumbnails(@Param("memberId") Long memberId);

	/**
	 * "전체 저장"의 대표 사진 키. 저장 최신순으로 가게별 최신 공개 리뷰 사진 1장씩, 최대 4장이다.
	 * 사진 없는 가게는 건너뛴다.
	 */
	List<String> findTotalThumbnails(@Param("memberId") Long memberId);

	/** 내가 저장(wish)한 가게 전체 수 */
	long countWishes(@Param("memberId") Long memberId);

	/**
	 * 보낸 필드만 바꾼다. 바뀐 값이 없어도 조건에 맞는 행이면 1을, 없거나 남의 목록이면 0을 돌려준다.
	 * 이름이 내 다른 목록과 같으면 DuplicateKeyException 이 난다.
	 */
	int update(@Param("listId") Long listId, @Param("memberId") Long memberId, @Param("nameSent") boolean nameSent,
		@Param("name") String name, @Param("memoSent") boolean memoSent, @Param("memo") String memo);

	/** 목록을 지운다. wish_list_item 은 ON DELETE CASCADE 로 함께 지워지고 wish 는 그대로다 */
	int delete(@Param("listId") Long listId, @Param("memberId") Long memberId);

}
