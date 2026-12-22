package com.suseong01.bite.domain.follow.exception;

import org.springframework.http.HttpStatus;

import com.suseong01.bite.global.exception.ErrorCode;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * follow 도메인 에러 코드. docs/apis/follow/error-codes.md 와 같은 내용을 유지한다. FUNC-FOLLOW-001
 */
@Getter
@RequiredArgsConstructor
public enum FollowErrorCode implements ErrorCode {

	MEMBER_NOT_FOUND(HttpStatus.NOT_FOUND, "회원을 찾을 수 없습니다."),
	SELF_FOLLOW(HttpStatus.BAD_REQUEST, "자기 자신은 팔로우할 수 없습니다.");

	private final HttpStatus status;
	private final String message;

}
