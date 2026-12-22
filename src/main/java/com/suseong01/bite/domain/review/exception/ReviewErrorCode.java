package com.suseong01.bite.domain.review.exception;

import org.springframework.http.HttpStatus;

import com.suseong01.bite.global.exception.ErrorCode;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * review 도메인 에러 코드. docs/apis/review/error-codes.md 와 같은 내용을 유지한다. FUNC-REVIEW-002
 * 지금까지 구현한 범위(리뷰 사진 업로드·방문 위치 인증·리뷰 상세)에서 쓰는 코드만 둔다. 나머지 코드는 해당 API 구현 때 표와 함께 추가한다.
 */
@Getter
@RequiredArgsConstructor
public enum ReviewErrorCode implements ErrorCode {

	STORE_NOT_FOUND(HttpStatus.NOT_FOUND, "가게를 찾을 수 없습니다."),
	STORE_CLOSED(HttpStatus.CONFLICT, "폐업한 가게입니다."),
	PHOTO_LIMIT_EXCEEDED(HttpStatus.BAD_REQUEST, "사진은 리뷰당 최대 10장까지 올릴 수 있습니다."),
	// FUNC-REVIEW-001
	PHOTO_NOT_FOUND(HttpStatus.NOT_FOUND, "사진을 찾을 수 없습니다."),
	REVIEW_ALREADY_EXISTS(HttpStatus.CONFLICT, "이미 이 가게에 리뷰를 작성했습니다."),
	// FUNC-REVIEW-011
	LOCATION_NOT_VERIFIED(HttpStatus.FORBIDDEN,
		"가게 근처에서만 리뷰를 쓸 수 있어요. 현재 위치를 확인하거나 이 가게에서 찍은 사진을 첨부해 주세요."),
	// FUNC-FOLLOW-003
	MEMBER_NOT_FOUND(HttpStatus.NOT_FOUND, "회원을 찾을 수 없습니다."),
	// FUNC-REVIEW-003
	REVIEW_NOT_FOUND(HttpStatus.NOT_FOUND, "리뷰를 찾을 수 없습니다.");

	private final HttpStatus status;
	private final String message;

}
