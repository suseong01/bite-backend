package com.suseong01.bite.domain.myp.dto;

/**
 * 저장 목록 만들기 요청 본문. 값 검증은 {@code MypWishListValidator} 가 한다. API-MYP-013
 *
 * @param name 목록 이름. 앞뒤 공백 제거 후 1~30자
 * @param memo 목록 메모. 앞뒤 공백 제거 후 최대 200자. 없거나 빈 문자열이면 null
 */
public record MypWishListCreateRequest(String name, String memo) {
}
