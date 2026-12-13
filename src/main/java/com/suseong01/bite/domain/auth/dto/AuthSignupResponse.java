package com.suseong01.bite.domain.auth.dto;

import lombok.Builder;

/**
 * 자체 회원가입 응답. FUNC-AUTH-001
 */
@Builder
public record AuthSignupResponse(Long memberId, String email, String nickname) {

}
