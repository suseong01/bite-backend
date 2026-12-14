package com.suseong01.bite.domain.auth.dto;

import lombok.Builder;

/**
 * GET /api/me 응답. 비밀번호 해시는 내보내지 않고 유무만 hasPassword 로 준다. FUNC-AUTH-008
 */
@Builder
public record AuthMyProfileResponse
	(Long memberId, String email, String nickname, String profileImageUrl, String role, boolean hasPassword,
	 boolean hasGoogle, long reviewCount, long followerCount, long followingCount) {
}
