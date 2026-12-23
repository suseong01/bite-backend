package com.suseong01.bite.domain.myp.dto;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * wish_list INSERT 용(MyBatis 매핑). FUNC-MYP-012
 * id 는 INSERT 후 생성 키가 채워진다.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class MypWishListInsertRow {

	/** INSERT 후 채워지는 생성 키 */
	private Long id;
	private Long memberId;
	private String name;
	private String memo;

}
