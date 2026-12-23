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
	MEMBER_NOT_FOUND(HttpStatus.NOT_FOUND, "회원을 찾을 수 없습니다."),

	// 구글 OAuth 실패. JSON 이 아니라 /login?errorCode={코드} 이동으로 전달된다. 상태값은 응답에 쓰이지 않는다. FUNC-AUTH-006
	GOOGLE_AUTH_DENIED(HttpStatus.UNAUTHORIZED, "구글 인증이 취소되거나 거절되었습니다. 다시 로그인해주세요."),
	INVALID_OAUTH_STATE(HttpStatus.UNAUTHORIZED, "로그인 요청이 만료되었거나 유효하지 않습니다. 다시 로그인해주세요."),
	GOOGLE_AUTH_FAILED(HttpStatus.UNAUTHORIZED, "구글 인증을 완료하지 못했습니다. 다시 로그인해주세요."),
	GOOGLE_EMAIL_NOT_VERIFIED(HttpStatus.UNAUTHORIZED, "구글 계정의 이메일 인증이 필요합니다."),

	// 구글 가입자 탈퇴 전 본인 확인(재인증) 실패. FUNC-AUTH-011
	REAUTH_REQUIRED(HttpStatus.UNAUTHORIZED, "본인 확인이 필요합니다.");

	private final HttpStatus status;
	private final String message;

}
