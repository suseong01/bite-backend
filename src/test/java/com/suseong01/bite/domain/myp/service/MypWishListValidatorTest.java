package com.suseong01.bite.domain.myp.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.suseong01.bite.domain.myp.dto.MypWishListCreateRequest;
import com.suseong01.bite.domain.myp.dto.MypWishListInput;
import com.suseong01.bite.domain.myp.dto.MypWishListUpdateRequest;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalErrorCode;

/**
 * 저장 목록 만들기·수정 입력 검증. FUNC-MYP-012, AC-MYP-012-01
 */
class MypWishListValidatorTest {

	private final MypWishListValidator validator = new MypWishListValidator();

	private static MypWishListUpdateRequest update(boolean sendName, String name, boolean sendMemo, String memo) {
		MypWishListUpdateRequest request = new MypWishListUpdateRequest();
		if (sendName) {
			request.setName(name);
		}
		if (sendMemo) {
			request.setMemo(memo);
		}
		return request;
	}

	private void assertInvalid(Runnable action) {
		assertThatThrownBy(action::run).isInstanceOfSatisfying(BusinessException.class,
			e -> assertThat(e.getErrorCode()).isEqualTo(GlobalErrorCode.INVALID_INPUT));
	}

	@Test
	@DisplayName("이름과 메모는 앞뒤 공백을 제거하고, 빈 메모는 null 이 된다")
	void createNormalizes() {
		MypWishListInput input = validator.validateCreate(new MypWishListCreateRequest("  주말 브런치 ", "   "));

		assertThat(input.name()).isEqualTo("주말 브런치");
		assertThat(input.memo()).isNull();
	}

	@Test
	@DisplayName("이름은 1~30자다. 없거나 공백뿐이거나 31자면 INVALID_INPUT")
	void createNameLength() {
		assertThat(validator.validateCreate(new MypWishListCreateRequest("가".repeat(30), null)).name()).hasSize(30);
		assertInvalid(() -> validator.validateCreate(new MypWishListCreateRequest(null, null)));
		assertInvalid(() -> validator.validateCreate(new MypWishListCreateRequest("   ", null)));
		assertInvalid(() -> validator.validateCreate(new MypWishListCreateRequest("가".repeat(31), null)));
		assertInvalid(() -> validator.validateCreate(null));
	}

	@Test
	@DisplayName("메모는 최대 200자다. 201자면 INVALID_INPUT")
	void createMemoLength() {
		assertThat(validator.validateCreate(new MypWishListCreateRequest("a", "나".repeat(200))).memo()).hasSize(200);
		assertInvalid(() -> validator.validateCreate(new MypWishListCreateRequest("a", "나".repeat(201))));
	}

	@Test
	@DisplayName("글자 수는 코드포인트로 센다. 이모지 30개는 허용한다")
	void countsCodePoints() {
		assertThat(validator.validateCreate(new MypWishListCreateRequest("🍜".repeat(30), null)).name())
			.isNotBlank();
		assertInvalid(() -> validator.validateCreate(new MypWishListCreateRequest("🍜".repeat(31), null)));
	}

	@Test
	@DisplayName("수정은 name·memo 를 하나도 보내지 않으면 INVALID_INPUT")
	void updateRequiresOneField() {
		assertInvalid(() -> validator.validateUpdate(update(false, null, false, null)));
		assertInvalid(() -> validator.validateUpdate(null));
	}

	@Test
	@DisplayName("수정은 보낸 필드만 표시한다. memo 를 null 로 보내면 메모 삭제로 본다")
	void updateTracksSentFields() {
		MypWishListInput onlyMemoNull = validator.validateUpdate(update(false, null, true, null));
		assertThat(onlyMemoNull.nameSent()).isFalse();
		assertThat(onlyMemoNull.memoSent()).isTrue();
		assertThat(onlyMemoNull.memo()).isNull();

		MypWishListInput onlyName = validator.validateUpdate(update(true, " 새 이름 ", false, null));
		assertThat(onlyName.nameSent()).isTrue();
		assertThat(onlyName.name()).isEqualTo("새 이름");
		assertThat(onlyName.memoSent()).isFalse();
	}

	@Test
	@DisplayName("수정에서 name 을 보냈다면 null·빈 값은 INVALID_INPUT")
	void updateNameCannotBeBlank() {
		assertInvalid(() -> validator.validateUpdate(update(true, null, false, null)));
		assertInvalid(() -> validator.validateUpdate(update(true, "  ", true, "메모")));
	}

}
