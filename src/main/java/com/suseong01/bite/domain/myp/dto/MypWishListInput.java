package com.suseong01.bite.domain.myp.dto;

/**
 * 검증·정규화를 마친 저장 목록 입력. FUNC-MYP-012
 * name·memo 는 앞뒤 공백이 제거되었고 빈 memo 는 null 이다. 수정에서는 보내지 않은 필드를 nameSent·memoSent 로 구분한다.
 */
public record MypWishListInput(String name, boolean nameSent, String memo, boolean memoSent) {
}
