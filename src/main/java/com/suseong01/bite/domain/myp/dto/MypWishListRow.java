package com.suseong01.bite.domain.myp.dto;

import java.time.LocalDateTime;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 저장 목록 한 행(MyBatis 매핑, wish_list ⟕ wish_list_item 개수). FUNC-MYP-012
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class MypWishListRow {

	private Long listId;
	private String name;
	/** 목록 메모. 없으면 null */
	private String memo;
	/** 담긴 가게 수 */
	private long storeCount;
	/** DB 서버 벽시계(KST). 응답에서 +09:00 을 붙인다 */
	private LocalDateTime createdAt;
	private LocalDateTime updatedAt;

}
