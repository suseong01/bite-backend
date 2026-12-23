package com.suseong01.bite.global.response;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.suseong01.bite.global.exception.GlobalErrorCode;

class ApiResponseTest {

	@Test
	void okWithDataSetsSuccessTrueAndNullCodeMessage() {
		ApiResponse<String> response = ApiResponse.ok("hello");

		assertThat(response.success()).isTrue();
		assertThat(response.code()).isNull();
		assertThat(response.message()).isNull();
		assertThat(response.data()).isEqualTo("hello");
	}

	@Test
	void okWithoutDataSetsNullData() {
		ApiResponse<Void> response = ApiResponse.ok();

		assertThat(response.success()).isTrue();
		assertThat(response.code()).isNull();
		assertThat(response.message()).isNull();
		assertThat(response.data()).isNull();
	}

	@Test
	void errorWithErrorCodeSetsCodeAndMessageAndNullData() {
		ApiResponse<Void> response = ApiResponse.error(GlobalErrorCode.INVALID_INPUT);

		assertThat(response.success()).isFalse();
		assertThat(response.code()).isEqualTo("INVALID_INPUT");
		assertThat(response.message()).isEqualTo("요청 값이 올바르지 않습니다.");
		assertThat(response.data()).isNull();
	}

}
