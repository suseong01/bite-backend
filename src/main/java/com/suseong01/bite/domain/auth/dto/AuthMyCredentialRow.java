package com.suseong01.bite.domain.auth.dto;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 비밀번호 변경용으로 읽은 회원 한 줄. passwordHash 가 null 이면 비밀번호가 없는(구글 가입) 회원이다. FUNC-AUTH-009
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AuthMyCredentialRow {

	private Long id;
	private String passwordHash;
}
