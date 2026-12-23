package com.suseong01.bite.domain.store.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.suseong01.bite.domain.store.dto.StorePhotoCondition;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalErrorCode;

/**
 * 가게 사진 목록 요청 검증. FUNC-STORE-017, API-STORE-006
 */
class StorePhotoValidatorTest {

	private final StorePhotoValidator validator = new StorePhotoValidator();

	private void assertInvalid(Long storeId, Integer page, Integer size) {
		assertThatThrownBy(() -> validator.validate(storeId, page, size)).isInstanceOfSatisfying(
			BusinessException.class, e -> assertThat(e.getErrorCode()).isEqualTo(GlobalErrorCode.INVALID_INPUT));
	}

	@Test
	@DisplayName("page·size 를 안 보내면 0페이지, 20개")
	void defaults() {
		StorePhotoCondition condition = validator.validate(7L, null, null);

		assertThat(condition.storeId()).isEqualTo(7L);
		assertThat(condition.page()).isZero();
		assertThat(condition.size()).isEqualTo(20);
		assertThat(condition.offset()).isZero();
	}

	@Test
	@DisplayName("offset 은 page * size 이고 큰 page 에서도 넘치지 않는다")
	void offset() {
		assertThat(validator.validate(7L, 3, 20).offset()).isEqualTo(60);
		assertThat(validator.validate(7L, Integer.MAX_VALUE, 50).offset()).isEqualTo((long) Integer.MAX_VALUE * 50);
	}

	@Test
	@DisplayName("가게 ID 는 1 이상이어야 한다")
	void storeIdRange() {
		assertInvalid(null, null, null);
		assertInvalid(0L, null, null);
		assertInvalid(-1L, null, null);
		assertThat(validator.validate(1L, null, null).storeId()).isEqualTo(1L);
	}

	@Test
	@DisplayName("page 는 0 이상만 허용한다")
	void pageRange() {
		assertInvalid(7L, -1, null);
		assertThat(validator.validate(7L, 0, null).page()).isZero();
	}

	@Test
	@DisplayName("size 는 1~50 만 허용한다")
	void sizeRange() {
		assertInvalid(7L, null, 0);
		assertInvalid(7L, null, 51);
		assertInvalid(7L, null, -5);
		assertThat(validator.validate(7L, null, 1).size()).isEqualTo(1);
		assertThat(validator.validate(7L, null, 50).size()).isEqualTo(50);
	}
}
