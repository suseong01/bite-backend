package com.suseong01.bite.domain.myp.dto;

import com.fasterxml.jackson.annotation.JsonSetter;

import lombok.Getter;

/**
 * 저장 목록 이름·메모 수정 요청 본문. API-MYP-016
 * 보낸 필드만 바꾸므로 "필드가 없음"과 "null 을 보냄"을 구분해야 한다(memo: null 은 메모 삭제).
 * Jackson 은 JSON 에 있는 필드의 세터만 부르기 때문에 세터에서 보냈는지를 기록한다.
 */
@Getter
public class MypWishListUpdateRequest {

	private String name;
	private boolean nameSent;
	private String memo;
	private boolean memoSent;

	@JsonSetter("name")
	public void setName(String name) {
		this.name = name;
		this.nameSent = true;
	}

	@JsonSetter("memo")
	public void setMemo(String memo) {
		this.memo = memo;
		this.memoSent = true;
	}

}
