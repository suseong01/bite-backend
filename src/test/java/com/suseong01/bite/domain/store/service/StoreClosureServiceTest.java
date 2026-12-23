package com.suseong01.bite.domain.store.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.suseong01.bite.domain.store.dto.StoreClosureResult;
import com.suseong01.bite.domain.store.dto.StoreStatus;

/**
 * FUNC-STORE-002 폐업 가게 처리
 */
class StoreClosureServiceTest {

	private final StoreClosureService closureService = new StoreClosureService();

	@Test
	@DisplayName("AC-STORE-002-01: 영업 중 가게는 폐업일과 함께 CLOSED가 된다")
	void openStoreBecomesClosed() {
		LocalDate closedAt = LocalDate.of(2026, 12, 1);

		StoreClosureResult result = closureService.close(StoreStatus.OPEN, null, closedAt, false);

		assertThat(result.status()).isEqualTo(StoreStatus.CLOSED);
		assertThat(result.closedAt()).isEqualTo(closedAt);
		assertThat(result.acceptPendingReports()).isFalse();
	}

	@Test
	@DisplayName("AC-STORE-002-04: 폐업 처리 시 대기 중 폐업 신고가 있으면 함께 닫도록 신호를 준다")
	void acceptsPendingReportOnClose() {
		StoreClosureResult result = closureService.close(
			StoreStatus.OPEN, null, LocalDate.of(2026, 12, 1), true);

		assertThat(result.status()).isEqualTo(StoreStatus.CLOSED);
		assertThat(result.acceptPendingReports()).isTrue();
	}

	@Test
	@DisplayName("이미 폐업한 가게는 폐업일을 유지하고 아무것도 바꾸지 않는다(멱등)")
	void alreadyClosedIsIdempotent() {
		LocalDate originalClosedAt = LocalDate.of(2026, 11, 20);

		// 새 폐업일·대기 신고가 들어와도 기존 폐업일을 유지하고 신고를 다시 닫지 않는다
		StoreClosureResult result = closureService.close(
			StoreStatus.CLOSED, originalClosedAt, LocalDate.of(2026, 12, 1), true);

		assertThat(result.status()).isEqualTo(StoreStatus.CLOSED);
		assertThat(result.closedAt()).isEqualTo(originalClosedAt);
		assertThat(result.acceptPendingReports()).isFalse();
	}

	@Test
	@DisplayName("AC-STORE-002-05: 재영업하면 OPEN이 되고 폐업일이 지워진다")
	void reopenClearsClosedAt() {
		StoreClosureResult result = closureService.reopen();

		assertThat(result.status()).isEqualTo(StoreStatus.OPEN);
		assertThat(result.closedAt()).isNull();
		assertThat(result.acceptPendingReports()).isFalse();
	}

	@Test
	@DisplayName("AC-STORE-002-06: 휴업하면 SUSPENDED가 되고 폐업일은 없으며 폐업 신고는 건드리지 않는다")
	void suspendHasNoClosedAt() {
		StoreClosureResult result = closureService.suspend();

		assertThat(result.status()).isEqualTo(StoreStatus.SUSPENDED);
		assertThat(result.closedAt()).isNull();
		assertThat(result.acceptPendingReports()).isFalse();
	}

	@Test
	@DisplayName("AC-STORE-002-07: 휴업 가게도 폐업하면 폐업일과 함께 CLOSED가 되고 대기 중 폐업 신고를 닫도록 신호를 준다")
	void suspendedStoreBecomesClosed() {
		LocalDate closedAt = LocalDate.of(2026, 12, 1);

		StoreClosureResult result = closureService.close(StoreStatus.SUSPENDED, null, closedAt, true);

		assertThat(result.status()).isEqualTo(StoreStatus.CLOSED);
		assertThat(result.closedAt()).isEqualTo(closedAt);
		assertThat(result.acceptPendingReports()).isTrue();
	}
}
