package com.suseong01.bite.domain.auth.dto;

import lombok.Builder;

/**
 * 로그인·재발급 응답 data. Refresh Token 은 쿠키로만 내려가므로 여기에 넣지 않는다.
 * FUNC-AUTH-003, FUNC-AUTH-004
 */
@Builder
public record AuthTokenResponse(String accessToken, long expiresIn, AuthMemberSummary member) {

}
