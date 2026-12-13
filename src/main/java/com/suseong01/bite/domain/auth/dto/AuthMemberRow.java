package com.suseong01.bite.domain.auth.dto;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AuthMemberRow {

	private Long id;
	private String email;
	private String passwordHash;
	private String nickname;
	private String role;
	private String status;

	public static AuthMemberRow newUser(String email, String passwordHash, String nickname) {
		AuthMemberRow row = new AuthMemberRow();
		row.email = email;
		row.passwordHash = passwordHash;
		row.nickname = nickname;
		row.role = "USER";
		row.status = "ACTIVE";
		return row;
	}
}
