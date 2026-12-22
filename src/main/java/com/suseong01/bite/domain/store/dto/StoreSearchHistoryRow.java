package com.suseong01.bite.domain.store.dto;

import java.time.LocalDateTime;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 최근 검색어 한 행(MyBatis 매핑). FUNC-STORE-016
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class StoreSearchHistoryRow {

	private Long historyId;
	private String keyword;
	/** DB 서버 벽시계(KST). 응답에서 +09:00 을 붙인다 */
	private LocalDateTime searchedAt;

}
