package com.suseong01.bite.domain.store.dto;

import java.time.LocalDateTime;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * wish 한 행(MyBatis 매핑). FUNC-MYP-001
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class StoreWishRow {

	private Long wishId;
	private Long storeId;
	/** 메모가 없으면 null */
	private String reason;
	/** DB 벽시계(KST) */
	private LocalDateTime createdAt;

}
