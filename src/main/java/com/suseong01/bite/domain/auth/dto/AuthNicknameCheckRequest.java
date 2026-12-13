package com.suseong01.bite.domain.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Builder;

/**
 * 닉네임 중복 확인 요청(쿼리 파라미터). 공백 제거 후 검증한다. FUNC-AUTH-002
 */
@Builder
public record AuthNicknameCheckRequest(@NotBlank @Size(min = 2, max = 30) String nickname) {

	public AuthNicknameCheckRequest {
		if (nickname != null) {
			nickname = nickname.trim();
		}
	}
}
