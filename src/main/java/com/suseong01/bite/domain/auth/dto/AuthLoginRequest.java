package com.suseong01.bite.domain.auth.dto;

import java.util.Locale;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.Builder;

/**
 * 자체 로그인 요청. 이메일은 공백 제거·소문자로 정리한다. FUNC-AUTH-003
 */
@Builder
public record AuthLoginRequest(@NotBlank @Email String email, @NotBlank String password) {

	public AuthLoginRequest {
		if (email != null) {
			email = email.trim().toLowerCase(Locale.ROOT);
		}
	}

	/** 비밀번호 원문이 로그에 남지 않도록 값을 가린다. */
	@Override
	public String toString() {
		return "AuthLoginRequest[email=" + email + ", password=****]";
	}
}
