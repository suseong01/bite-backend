package com.suseong01.bite.global.response;

import com.suseong01.bite.global.exception.ErrorCode;

/**
 * 모든 API(구글 OAuth 리다이렉트 제외)에서 사용하는 공통 응답 래퍼.
 * 필드 4개는 항상 내려가며({@code null} 포함) {@code @JsonInclude}로 생략하지 않는다.
 * 성공: {@code success=true, code=null, message=null}, HTTP 200
 * 에러: {@code success=false, code/message=에러 코드 표의 값, data=null}
 */
public record ApiResponse<T>(boolean success, String code, String message, T data) {

	public static <T> ApiResponse<T> ok(T data) {
		return new ApiResponse<>(true, null, null, data);
	}

	/** 돌려줄 데이터가 없는 성공(삭제, 로그아웃, 팔로우 등): {@code data=null} */
	public static ApiResponse<Void> ok() {
		return new ApiResponse<>(true, null, null, null);
	}

	public static <T> ApiResponse<T> error(ErrorCode errorCode) {
		return new ApiResponse<>(false, errorCode.getCode(), errorCode.getMessage(), null);
	}

}
