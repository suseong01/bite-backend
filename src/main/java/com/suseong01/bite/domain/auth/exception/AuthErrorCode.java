package com.suseong01.bite.domain.auth.exception;

import org.springframework.http.HttpStatus;

import com.suseong01.bite.global.exception.ErrorCode;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * auth 도메인 에러 코드. docs/apis/auth/error-codes.md 와 같은 내용을 유지한다. FUNC-AUTH-001
 */
@Getter
@RequiredArgsConstructor
public enum AuthErrorCode implements ErrorCode {

	EMAIL_DUPLICATE(HttpStatus.CONFLICT, "이미 사용 중인 이메일입니다."),
	NICKNAME_DUPLICATE(HttpStatus.CONFLICT, "이미 사용 중인 닉네임입니다."),
	LOGIN_FAILED(HttpStatus.UNAUTHORIZED, "이메일 또는 비밀번호가 올바르지 않습니다."),
	REFRESH_EXPIRED(HttpStatus.UNAUTHORIZED, "다시 로그인해 주세요."),
	MEMBER_NOT_FOUND(HttpStatus.NOT_FOUND, "회원을 찾을 수 없습니다.");

	private final HttpStatus status;
	private final String message;

}
