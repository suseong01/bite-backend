package com.suseong01.bite.domain.store.dto;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;

/**
 * wish 저장 값. INSERT 후 {@code id} 에 생성 키가 채워진다. FUNC-MYP-001
 */
@Getter
@RequiredArgsConstructor
public class StoreWishInsertRow {

	@Setter
	private Long id;
	private final Long memberId;
	private final Long storeId;
	private final String reason;

}
