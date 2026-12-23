package com.suseong01.bite.domain.myp.dto;

import com.fasterxml.jackson.annotation.JsonSetter;

import lombok.Getter;

/**
 * 저장 메모 수정 요청. API-MYP-003
 * reason 필드가 없으면 오류이고 null 이면 메모 삭제라, 세터에서 보냈는지를 기록해 구분한다.
 */
@Getter
public class MypWishUpdateRequest {

	private String reason;
	private boolean reasonSent;

	@JsonSetter("reason")
	public void setReason(String reason) {
		this.reason = reason;
		this.reasonSent = true;
	}

}
