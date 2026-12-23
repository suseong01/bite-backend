package com.suseong01.bite.domain.store.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 저장 목록 한 페이지의 한 행(MyBatis 매핑): wish 와 가게 좌표. FUNC-MYP-003
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class StoreWishListRow {

	private Long wishId;
	private Long storeId;
	/** 메모가 없으면 null */
	private String reason;
	/** DB 벽시계(KST) */
	private LocalDateTime createdAt;
	/** 좌표가 없는 가게는 null */
	private BigDecimal lat;
	private BigDecimal lng;

}
