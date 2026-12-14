package com.suseong01.bite.domain.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 회원 탈퇴 요청. 지금은 비밀번호 확인만 받는다. 구글 재인증 토큰(reauthToken)은 구글 로그인 이슈에서 추가한다.
 * FUNC-AUTH-011
 */
public record AuthMyWithdrawRequest(@NotBlank @Size(max = 64) String password) {

	/** 비밀번호 원문이 로그에 남지 않도록 값을 가린다. */
	@Override
	public String toString() {
		return "AuthMyWithdrawRequest[password=****]";
	}
}
