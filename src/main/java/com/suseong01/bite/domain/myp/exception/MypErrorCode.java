package com.suseong01.bite.domain.myp.exception;

import org.springframework.http.HttpStatus;

import com.suseong01.bite.global.exception.ErrorCode;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * myp 도메인 에러 코드. docs/apis/myp/error-codes.md 와 같은 내용을 유지한다. FUNC-MYP-012
 * 지금까지 구현한 범위(저장 목록)에서 쓰는 코드만 둔다. 나머지 코드는 해당 API 구현 때 표와 함께 추가한다.
 */
@Getter
@RequiredArgsConstructor
public enum MypErrorCode implements ErrorCode {

	// FUNC-MYP-001
	WISH_ALREADY_EXISTS(HttpStatus.CONFLICT, "이미 저장한 가게입니다."),
	// FUNC-MYP-002
	WISH_NOT_FOUND(HttpStatus.NOT_FOUND, "저장한 가게를 찾을 수 없습니다."),
	// FUNC-MYP-012
	WISH_LIST_NOT_FOUND(HttpStatus.NOT_FOUND, "저장 목록을 찾을 수 없습니다."),
	WISH_LIST_NAME_DUPLICATE(HttpStatus.CONFLICT, "이미 같은 이름의 저장 목록이 있습니다.");

	private final HttpStatus status;
	private final String message;

}
