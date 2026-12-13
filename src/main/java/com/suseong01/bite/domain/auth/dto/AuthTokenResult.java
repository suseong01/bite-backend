package com.suseong01.bite.domain.auth.dto;

/**
 * 로그인·재발급 처리 결과. response 는 응답 본문, refreshToken 원문은 쿠키로 보낸다.
 * 이 객체는 서버 안에서만 쓰고 그대로 응답으로 내보내지 않는다.
 * FUNC-AUTH-003, FUNC-AUTH-004
 */
public record AuthTokenResult(AuthTokenResponse response, String refreshToken) {

}
