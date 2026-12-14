package com.suseong01.bite.domain.auth.dto;

import java.time.LocalDateTime;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * refresh_token 테이블 매핑 객체. 토큰 원문은 저장하지 않으므로 해시만 담는다.
 * FUNC-AUTH-003, FUNC-AUTH-004, FUNC-AUTH-005
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AuthRefreshTokenRow {

	private Long id;
	private Long memberId;
	private String tokenHash;
	private LocalDateTime expiresAt;
	/** 폐기되지 않았으면 null */
	private LocalDateTime revokedAt;

}
