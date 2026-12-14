package com.suseong01.bite.domain.auth.dto;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * MY 프로필 조회 결과 한 줄. member + 구글 연결 여부 + 개수들. FUNC-AUTH-008
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AuthMyProfileRow {

	private Long id;
	private String email;
	private String nickname;
	private String profileImageKey;
	private String role;
	private boolean hasPassword;
	private boolean hasGoogle;
	private long reviewCount;
	private long followerCount;
	private long followingCount;
}
