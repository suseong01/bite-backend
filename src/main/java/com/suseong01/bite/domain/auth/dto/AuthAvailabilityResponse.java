package com.suseong01.bite.domain.auth.dto;

import lombok.Builder;

/**
 * 이메일·닉네임 사용 가능 여부 응답. FUNC-AUTH-002
 */
@Builder
public record AuthAvailabilityResponse(boolean available) {

}
