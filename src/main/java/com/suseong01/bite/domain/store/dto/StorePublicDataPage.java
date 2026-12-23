package com.suseong01.bite.domain.store.dto;

import java.util.List;

/**
 * 공공데이터 API가 돌려준 한 페이지. FUNC-STORE-001
 *
 * @param rows 이 페이지의 가게 행(없으면 빈 목록)
 * @param totalCount 조건에 맞는 전체 건수(페이지 반복 종료 판단에 쓴다)
 */
public record StorePublicDataPage(List<StoreSyncRow> rows, int totalCount) {

}
