package com.suseong01.bite.domain.store.exception;

import org.springframework.http.HttpStatus;

import com.suseong01.bite.global.exception.ErrorCode;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * store 도메인 에러 코드. docs/apis/store/error-codes.md 와 같은 내용을 유지한다. FUNC-STORE-016, FUNC-STORE-017
 * 지금까지 구현한 범위(가게 상세·사진 더보기·최근 검색어)에서 쓰는 코드만 둔다. 나머지 코드는 해당 API 구현 때 표와 함께 추가한다.
 */
@Getter
@RequiredArgsConstructor
public enum StoreErrorCode implements ErrorCode {

	STORE_NOT_FOUND(HttpStatus.NOT_FOUND, "가게를 찾을 수 없습니다."),
	// FUNC-MYP-001
	STORE_CLOSED(HttpStatus.CONFLICT, "폐업한 가게입니다."),
	HISTORY_NOT_FOUND(HttpStatus.NOT_FOUND, "검색 기록을 찾을 수 없습니다.");

	private final HttpStatus status;
	private final String message;

}
