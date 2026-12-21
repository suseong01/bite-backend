package com.suseong01.bite.domain.store.dto;

/**
 * 검증을 마친 가게 사진 목록 조회 조건. 매퍼에 그대로 넘긴다. FUNC-STORE-017
 *
 * @param storeId 가게 ID
 * @param page    0부터 시작하는 페이지 번호
 * @param size    페이지 크기(1~50)
 */
public record StorePhotoCondition(Long storeId, int page, int size) {

	/** SQL {@code LIMIT} 에 넘길 건너뛸 행 수 */
	public long offset() {
		return (long) page * size;
	}
}
