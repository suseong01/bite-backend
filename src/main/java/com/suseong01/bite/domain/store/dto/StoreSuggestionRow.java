package com.suseong01.bite.domain.store.dto;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 검색어 미리보기의 한 행(MyBatis 매핑). FUNC-STORE-005
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class StoreSuggestionRow {

	private Long storeId;
	private String name;
	private String categoryName;
	private String regionName;
	private String roadAddress;
	private String jibunAddress;

}
