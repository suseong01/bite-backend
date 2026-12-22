package com.suseong01.bite.domain.auth.dto;

/**
 * 프로필 사진 변경 응답. FUNC-AUTH-013
 *
 * @param profileImageUrl 새 사진의 전체 URL
 */
public record AuthProfileImageResponse(String profileImageUrl) {
}
