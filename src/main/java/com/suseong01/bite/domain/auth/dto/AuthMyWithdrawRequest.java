package com.suseong01.bite.domain.auth.dto;

import jakarta.validation.constraints.Size;

/**
 * 회원 탈퇴 요청. 본인 확인 값은 둘 중 하나가 필요하다. 둘 다 오면 reauthToken 을 먼저 검증한다.
 * 둘 다 없는 경우는 서비스가 INVALID_INPUT 으로 처리한다. FUNC-AUTH-011, API-AUTH-014
 *
 * @param password    현재 비밀번호(비밀번호가 있는 회원)
 * @param reauthToken 구글 재인증으로 받은 탈퇴용 토큰(API-AUTH-013)
 */
public record AuthMyWithdrawRequest(@Size(max = 64) String password, @Size(max = 2048) String reauthToken) {

	/** 비밀번호·토큰 원문이 로그에 남지 않도록 값을 가린다. */
	@Override
	public String toString() {
		return "AuthMyWithdrawRequest[password=****, reauthToken=****]";
	}
}
