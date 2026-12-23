package com.suseong01.bite.global.response;

import java.util.List;

/**
 * 페이징 목록 API 공통 응답 객체.
 *
 * @param items      목록 데이터 (결과가 없으면 빈 리스트)
 * @param page       현재 페이지 번호 (0부터 시작)
 * @param size       요청한 한 페이지 개수
 * @param totalCount 조건에 맞는 전체 개수
 * @param hasNext    다음 페이지 존재 여부
 */
public record PageResponse<T>(
	List<T> items,
	int page,
	int size,
	long totalCount,
	boolean hasNext
) {

	public PageResponse {
		items = items == null ? List.of() : items;
	}

	public static <T> PageResponse<T> of(List<T> items, int page, int size, long totalCount) {
		boolean hasNext = size > 0 && (long) (page + 1) * size < totalCount;
		return new PageResponse<>(items, page, size, totalCount, hasNext);
	}

}
