package com.suseong01.bite.domain.admin.exception;

import org.springframework.http.HttpStatus;

import com.suseong01.bite.global.exception.ErrorCode;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * admin 도메인 에러 코드. docs/apis/admin/error-codes.md 와 같은 내용을 유지한다. FUNC-ADMIN-005
 * 지금 구현한 API 가 쓰는 코드만 둔다. 나머지 코드는 해당 API 구현 때 표와 함께 추가한다.
 */
@Getter
@RequiredArgsConstructor
public enum AdminErrorCode implements ErrorCode {

	BATCH_RUNNING(HttpStatus.CONFLICT, "같은 작업이 이미 실행 중입니다."),
	BITE100_ALREADY_SELECTED(HttpStatus.CONFLICT, "이미 BITE 100을 선정한 연도입니다.");

	private final HttpStatus status;
	private final String message;

}
