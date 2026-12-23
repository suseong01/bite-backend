package com.suseong01.bite.domain.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 비밀번호 변경·최초 설정 요청. currentPassword 는 비밀번호가 있는 회원만 필수라서 여기서는 검증하지 않고 서비스가 판단한다.
 * 비밀번호는 공백도 글자라서 trim 하지 않는다. FUNC-AUTH-009, FUNC-AUTH-010
 */
public record AuthMyPasswordRequest(@Size(max = 64) String currentPassword,
									@NotBlank @Size(min = 8, max = 64) @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).+$") String newPassword) {

	/** 비밀번호 원문이 로그에 남지 않도록 값을 가린다. */
	@Override
	public String toString() {
		return "AuthMyPasswordRequest[currentPassword=****, newPassword=****]";
	}
}
