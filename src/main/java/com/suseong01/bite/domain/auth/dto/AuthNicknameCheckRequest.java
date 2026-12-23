package com.suseong01.bite.domain.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Builder;

/**
 * 닉네임 중복 확인 요청(쿼리 파라미터). 공백 제거 후 검증한다. "탈퇴회원_"로 시작하는 값은 가입·수정이 막으므로 여기서도 막는다. FUNC-AUTH-002
 */
@Builder
public record AuthNicknameCheckRequest(@NotBlank @Size(min = 2, max = 30) @Pattern(regexp = "^(?!탈퇴회원_).*$") String nickname) {

	public AuthNicknameCheckRequest {
		if (nickname != null) {
			nickname = nickname.trim();
		}
	}
}
