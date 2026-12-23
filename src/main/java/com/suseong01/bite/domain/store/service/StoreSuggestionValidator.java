package com.suseong01.bite.domain.store.service;

import org.springframework.stereotype.Component;

import com.suseong01.bite.domain.store.dto.StoreSuggestionCondition;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalErrorCode;

/**
 * 검색어 미리보기 요청의 keyword·limit 을 검증하고 조회 조건으로 바꾼다. DB 는 보지 않는다. FUNC-STORE-005
 */
@Component
public class StoreSuggestionValidator {

	static final int DEFAULT_LIMIT = 8;
	static final int MAX_LIMIT = 10;
	static final int MAX_KEYWORD_LENGTH = 100;

	/**
	 * @param keyword 앞뒤 공백을 지운 뒤 1~100자여야 한다
	 * @param limit   없으면 8. 1~10
	 * @throws BusinessException 빈 검색어·100자 초과·limit 범위 오류는 {@link GlobalErrorCode#INVALID_INPUT}
	 */
	public StoreSuggestionCondition validate(String keyword, Integer limit) {
		if (keyword == null) {
			throw new BusinessException(GlobalErrorCode.INVALID_INPUT);
		}
		String trimmed = keyword.strip();
		if (trimmed.isEmpty() || trimmed.length() > MAX_KEYWORD_LENGTH) {
			throw new BusinessException(GlobalErrorCode.INVALID_INPUT);
		}
		int max = limit == null ? DEFAULT_LIMIT : limit;
		if (max < 1 || max > MAX_LIMIT) {
			throw new BusinessException(GlobalErrorCode.INVALID_INPUT);
		}
		return new StoreSuggestionCondition(StoreKeywordEscaper.escapeLike(trimmed), max);
	}
}
