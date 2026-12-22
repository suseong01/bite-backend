package com.suseong01.bite.domain.store.dto;

import java.time.LocalDateTime;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 최근 본 가게 한 행(MyBatis 매핑). 가게 카드는 가게 ID 목록으로 따로 조립한다. FUNC-STORE-016
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class StoreRecentViewRow {

	private Long storeId;
	/** DB 서버 벽시계(KST). 응답에서 +09:00 을 붙인다 */
	private LocalDateTime viewedAt;

}
