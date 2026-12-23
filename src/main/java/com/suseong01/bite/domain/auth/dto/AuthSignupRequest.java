package com.suseong01.bite.domain.auth.dto;

import java.util.Locale;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Builder;

/**
 * 자체 회원가입 요청. 이메일은 공백 제거·소문자, 닉네임은 공백 제거로 정리한다. "탈퇴회원_"로 시작하는 닉네임은 탈퇴 익명 닉네임과 겹치므로 막는다. FUNC-AUTH-001
 */
@Builder
public record AuthSignupRequest(@NotBlank @Email @Size(max = 255) String email,
								@NotBlank @Size(min = 8, max = 64) @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).+$") String password,
								@NotBlank @Size(min = 2, max = 30) @Pattern(regexp = "^(?!탈퇴회원_).*$") String nickname) {

	public AuthSignupRequest {
		if (email != null) {
			email = email.trim().toLowerCase(Locale.ROOT);
		}
		if (nickname != null) {
			nickname = nickname.trim();
		}
	}

	/** 비밀번호 원문이 로그에 남지 않도록 값을 가린다. */
	@Override
	public String toString() {
		return "AuthSignupRequest[email=" + email + ", password=****, nickname=" + nickname + "]";
	}
}
