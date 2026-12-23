package com.suseong01.bite.domain.store.dto;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 로그인 회원의 이 가게에 대한 찜·리뷰 ID(MyBatis 매핑). 없으면 각각 null. FUNC-STORE-008
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class StoreMyRow {

	/** 가고 싶은 곳에 저장했으면 wish.id */
	private Long wishId;
	/** 이 가게에 쓴 리뷰 ID. 숨김(HIDDEN) 리뷰도 포함한다 */
	private Long reviewId;

}
