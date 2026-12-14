package com.suseong01.bite.domain.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 닉네임 변경 요청. 앞뒤 공백을 지운 뒤 길이를 검증한다. FUNC-AUTH-009
 */
public record AuthMyNicknameRequest(@NotBlank @Size(min = 2, max = 30) String nickname) {

	public AuthMyNicknameRequest {
		if (nickname != null) {
			nickname = nickname.trim();
		}
	}
}
