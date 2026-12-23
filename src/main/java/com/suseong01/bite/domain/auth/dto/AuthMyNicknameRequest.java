package com.suseong01.bite.domain.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 닉네임 변경 요청. 앞뒤 공백을 지운 뒤 길이를 검증한다. 탈퇴 회원 익명 닉네임과 겹치지 않게 "탈퇴회원_"로 시작하는 값은 막는다. FUNC-AUTH-009
 */
public record AuthMyNicknameRequest(@NotBlank @Size(min = 2, max = 30) @Pattern(regexp = "^(?!탈퇴회원_).*$") String nickname) {

	public AuthMyNicknameRequest {
		if (nickname != null) {
			nickname = nickname.trim();
		}
	}
}
