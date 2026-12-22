package com.suseong01.bite.domain.store.dto;

/**
 * 카카오 키워드 검색 결과 한 건. 판정에 쓰는 값만 담고, 장소 ID 외에는 저장하지 않는다. FUNC-STORE-012
 *
 * @param id 카카오 장소 ID
 * @param name 장소 이름
 * @param jibunAddress 지번 주소
 * @param roadAddress 도로명 주소
 */
public record StoreKakaoPlace(String id, String name, String jibunAddress, String roadAddress) {
}
