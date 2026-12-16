package com.suseong01.bite.domain.auth.dto;

import lombok.Builder;

/**
 * 재인증 토큰 교환 응답 data. 탈퇴(API-AUTH-014)에만 쓸 수 있는 5분짜리 토큰이다. API-AUTH-013, FUNC-AUTH-011
 *
 * @param reauthToken 서버 서명 토큰(memberId, purpose=WITHDRAW, 만료 시각). 저장하지 않는다.
 * @param expiresIn   남은 유효 시간(초). 항상 300
 */
@Builder
public record AuthReauthTokenResponse(String reauthToken, long expiresIn) {

	/** 토큰 원문이 로그에 남지 않도록 값을 가린다. */
	@Override
	public String toString() {
		return "AuthReauthTokenResponse[reauthToken=****, expiresIn=" + expiresIn + "]";
	}
}
