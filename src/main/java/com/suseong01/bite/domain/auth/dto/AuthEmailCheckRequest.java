package com.suseong01.bite.domain.auth.dto;

import java.util.Locale;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Builder;

/**
 * 이메일 중복 확인 요청(쿼리 파라미터). 공백 제거·소문자로 정리한 뒤 검증한다. FUNC-AUTH-002
 */
@Builder
public record AuthEmailCheckRequest(@NotBlank @Email @Size(max = 255) String email) {

	public AuthEmailCheckRequest {
		if (email != null) {
			email = email.trim().toLowerCase(Locale.ROOT);
		}
	}
}
