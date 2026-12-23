package com.suseong01.bite.domain.auth.dto;

import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * member 테이블 매핑 객체. FUNC-AUTH-001
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AuthMemberRow {

	private Long id;
	private String email;
	private String passwordHash;
	private String nickname;
	private String profileImageKey;
	private String role;
	private String status;

	/** 가입용. role=USER, status=ACTIVE 는 여기서 고정한다. */
	@Builder
	private AuthMemberRow(String email, String passwordHash, String nickname) {
		this.email = email;
		this.passwordHash = passwordHash;
		this.nickname = nickname;
		this.role = "USER";
		this.status = "ACTIVE";
	}
}
