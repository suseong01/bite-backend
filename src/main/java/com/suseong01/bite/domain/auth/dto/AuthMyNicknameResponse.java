package com.suseong01.bite.domain.auth.dto;

import lombok.Builder;

/**
 * 닉네임 변경 응답. FUNC-AUTH-009
 */
@Builder
public record AuthMyNicknameResponse(Long memberId, String nickname) {

}
