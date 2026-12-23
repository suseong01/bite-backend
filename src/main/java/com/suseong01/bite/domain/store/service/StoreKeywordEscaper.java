package com.suseong01.bite.domain.store.service;

/**
 * 가게 이름 LIKE 검색어의 특수문자를 이스케이프한다. FUNC-STORE-004, FUNC-STORE-005
 * 이스케이프 문자는 {@code !} 이며 SQL 쪽에서 {@code ESCAPE '!'} 로 짝을 맞춘다(백슬래시 처리 차이를 피한다).
 */
final class StoreKeywordEscaper {

	private StoreKeywordEscaper() {
	}

	/** {@code !}, {@code %}, {@code _} 앞에 {@code !} 를 붙인다 */
	static String escapeLike(String keyword) {
		return keyword.replace("!", "!!").replace("%", "!%").replace("_", "!_");
	}
}
