package com.suseong01.bite.domain.store.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 동기화 때 읽는 기존 {@code store} 행(MyBatis 매핑용). FUNC-STORE-001
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class StoreSyncCurrentRow {

	private Long id;
	private String roadAddress;
	private String jibunAddress;
	private StoreStatus status;
	private LocalDate closedAt;
	/** 관리자가 좌표를 직접 고쳤으면 그 시각, 아니면 null */
	private LocalDateTime locationFixedAt;
	private Integer specialtyCategoryId;

}
