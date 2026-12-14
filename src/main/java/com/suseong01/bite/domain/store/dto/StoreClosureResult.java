package com.suseong01.bite.domain.store.dto;

import java.time.LocalDate;

import lombok.Builder;

/**
 * 폐업·재영업 상태 전이 결과. FUNC-STORE-002
 * {@code acceptPendingReports}가 {@code true}면 이 가게의 대기 중 폐업 신고를 함께 {@code ACCEPTED}로 닫아야 한다.
 * 실제 {@code store}·{@code store_report} 반영은 호출하는 쪽(가게 동기화 FUNC-STORE-001, 관리자 신고 처리)이 한다.
 */
@Builder
public record StoreClosureResult(StoreStatus status, LocalDate closedAt, boolean acceptPendingReports) {

}
