package com.suseong01.bite.global.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

/**
 * API 공통 규약({@code docs/apis/conventions.md})에 정의된 공통 에러 코드.
 */
@Getter
@RequiredArgsConstructor
public enum GlobalErrorCode implements ErrorCode {

	INVALID_INPUT(HttpStatus.BAD_REQUEST, "요청 값이 올바르지 않습니다."),
	INVALID_DATE_FORMAT(HttpStatus.BAD_REQUEST, "날짜 형식이 올바르지 않습니다."),
	INVALID_SORT(HttpStatus.BAD_REQUEST, "정렬 기준이 올바르지 않습니다."),
	UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "로그인이 필요합니다."),
	TOKEN_EXPIRED(HttpStatus.UNAUTHORIZED, "로그인이 만료되었습니다."),
	MEMBER_SANCTIONED(HttpStatus.FORBIDDEN, "이용이 제한된 계정입니다."),
	FORBIDDEN(HttpStatus.FORBIDDEN, "권한이 없습니다."),
	API_NOT_FOUND(HttpStatus.NOT_FOUND, "존재하지 않는 API입니다."),
	FILE_TOO_LARGE(HttpStatus.CONTENT_TOO_LARGE, "사진은 장당 10MB 이하여야 합니다."),
	UNSUPPORTED_FILE_TYPE(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "jpg, png, webp 파일만 올릴 수 있습니다."),
	INTERNAL_SERVER_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "일시적인 오류가 발생했습니다. 잠시 후 다시 시도해주세요."),
	EXTERNAL_API_ERROR(HttpStatus.BAD_GATEWAY, "외부 서비스에 연결하지 못했습니다. 잠시 후 다시 시도해주세요."),
	SERVICE_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "일시적으로 서비스를 이용할 수 없습니다. 잠시 후 다시 시도해주세요.");

	private final HttpStatus status;
	private final String message;

}
