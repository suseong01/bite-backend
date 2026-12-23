package com.suseong01.bite.domain.store.dto;

/**
 * 검증을 마친 검색어 미리보기 조건. FUNC-STORE-005
 *
 * @param keywordPattern LIKE 특수문자를 {@code !} 로 이스케이프한 검색어(앞뒤 공백 제거 후 1~100자)
 * @param limit          최대 개수(1~10)
 */
public record StoreSuggestionCondition(String keywordPattern, int limit) {
}
