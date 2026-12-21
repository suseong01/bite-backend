package com.suseong01.bite.domain.store.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.suseong01.bite.domain.store.dto.StoreSuggestionCondition;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalErrorCode;

/**
 * 검색어 미리보기 요청 검증. FUNC-STORE-005, AC-STORE-005-05
 */
class StoreSuggestionValidatorTest {

	private final StoreSuggestionValidator validator = new StoreSuggestionValidator();

	private void assertInvalid(String keyword, Integer limit) {
		assertThatThrownBy(() -> validator.validate(keyword, limit)).isInstanceOfSatisfying(BusinessException.class,
			e -> assertThat(e.getErrorCode()).isEqualTo(GlobalErrorCode.INVALID_INPUT));
	}

	@Test
	@DisplayName("limit 를 안 보내면 8개이고 검색어 앞뒤 공백은 지운다")
	void defaults() {
		StoreSuggestionCondition condition = validator.validate("  멘야  ", null);

		assertThat(condition.keywordPattern()).isEqualTo("멘야");
		assertThat(condition.limit()).isEqualTo(8);
	}

	@Test
	@DisplayName("%, _, ! 는 LIKE 용으로 이스케이프된다 (AC-005-05)")
	void escapesLikeCharacters() {
		assertThat(validator.validate("50%_!", 3).keywordPattern()).isEqualTo("50!%!_!!");
	}

	@Test
	@DisplayName("검색어가 없거나 공백뿐이거나 100자를 넘으면 INVALID_INPUT, 100자는 허용")
	void keywordLength() {
		assertInvalid(null, null);
		assertInvalid("", null);
		assertInvalid("   ", null);
		assertInvalid("a".repeat(101), null);
		assertThat(validator.validate("a".repeat(100), null).keywordPattern()).hasSize(100);
	}

	@Test
	@DisplayName("limit 는 1~10 만 허용한다")
	void limitRange() {
		assertInvalid("멘야", 0);
		assertInvalid("멘야", 11);
		assertInvalid("멘야", -1);
		assertThat(validator.validate("멘야", 1).limit()).isEqualTo(1);
		assertThat(validator.validate("멘야", 10).limit()).isEqualTo(10);
	}
}
