package com.suseong01.bite.domain.common.service;

import java.util.Map;
import java.util.Set;

/**
 * 특화 카테고리를 대표 기본(category.parent_id) 말고도 허용하는 기본 카테고리 설정. FUNC-COMMON-002 허용표
 * ID 는 환경마다 다를 수 있어 이름으로 관리한다. 여기에 없는 특화는 대표 기본에서만 허용한다.
 */
final class CategorySpecialtyPolicy {

	/** 특화 카테고리 이름 → 추가로 허용하는 기본 카테고리 이름 */
	private static final Map<String, Set<String>> EXTRA_BASES_BY_SPECIALTY = Map.of(
		"냉면", Set.of("분식", "기타"),
		"국밥", Set.of("분식", "기타"),
		"라멘", Set.of("한식", "분식", "기타"),
		"오마카세", Set.of("한식", "양식", "기타"),
		"돈카츠", Set.of("양식", "한식", "분식", "기타"),
		"스페셜티 커피", Set.of("기타"),
		"수제버거", Set.of("양식", "기타"));

	private CategorySpecialtyPolicy() {
	}

	static boolean allowsExtra(String specialtyName, String baseName) {
		return EXTRA_BASES_BY_SPECIALTY.getOrDefault(specialtyName, Set.of()).contains(baseName);
	}
}
