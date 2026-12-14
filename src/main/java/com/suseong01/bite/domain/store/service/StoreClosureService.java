package com.suseong01.bite.domain.store.service;

import java.time.LocalDate;

import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.store.dto.StoreClosureResult;
import com.suseong01.bite.domain.store.dto.StoreStatus;

/**
 * 가게 폐업·휴업·재영업 상태 전이를 결정한다. FUNC-STORE-002
 * 폐업한 가게를 지우지 않고 {@code status=CLOSED}와 폐업일만 기록해 리뷰·찜 등 이력을 보존한다.
 * 실제 {@code store}·{@code store_report} 반영, 랭킹 후보 제외는 호출하는 쪽의 책임이다.
 * (상태 전이와 멱등 규칙만 담당하며 DB에 접근하지 않는다)
 */
@Service
public class StoreClosureService {

	/**
	 * FUNC-STORE-002: 폐업 상태로 전이한다.
	 * 동기화 배치에서 영업상태가 폐업으로 바뀐 가게, 또는 관리자가 폐업 신고를 처리한 가게에 쓴다.
	 * 영업 중(OPEN)과 휴업(SUSPENDED) 가게 모두 폐업으로 바뀐다.
	 *
	 * @param currentStatus 현재 상태
	 * @param currentClosedAt 현재 폐업일(이미 폐업이면 유지할 값)
	 * @param newClosedAt 새로 기록할 폐업일(공공데이터 폐업일자, 없으면 처리일)
	 * @param hasPendingClosureReport 이 가게에 대기 중(PENDING) 폐업 신고가 있는지
	 * @return 전이 결과. 이미 폐업이면 변경 없이 그대로 돌려준다(멱등)
	 */
	public StoreClosureResult close(StoreStatus currentStatus, LocalDate currentClosedAt,
		LocalDate newClosedAt, boolean hasPendingClosureReport) {
		// 이미 폐업: 아무것도 바꾸지 않는다(멱등). 신고도 이미 처리됐으므로 다시 닫지 않는다.
		if (currentStatus == StoreStatus.CLOSED) {
			return new StoreClosureResult(StoreStatus.CLOSED, currentClosedAt, false);
		}

		// 영업 → 폐업: 폐업일을 기록하고, 대기 중 폐업 신고가 있으면 함께 닫도록 신호를 준다.
		return new StoreClosureResult(StoreStatus.CLOSED, newClosedAt, hasPendingClosureReport);
	}

	/**
	 * FUNC-STORE-002: 재영업 상태로 전이한다. 공공데이터 영업상태가 영업으로 돌아온 가게(폐업·휴업에서)에 쓴다.
	 * 이미 영업 중인 가게에 호출해도 결과가 같다(멱등).
	 *
	 * @return 영업 상태 + 폐업일 제거
	 */
	public StoreClosureResult reopen() {
		return new StoreClosureResult(StoreStatus.OPEN, null, false);
	}

	/**
	 * FUNC-STORE-002: 휴업 상태로 전이한다. 공공데이터 영업상태코드가 휴업(02)인 가게에 쓴다.
	 * 휴업은 폐업이 아니므로 폐업일을 지우고, 폐업 신고는 건드리지 않는다. 이미 휴업이어도 결과가 같다(멱등).
	 * 관리자가 폐업 처리한 가게를 휴업으로 되돌리지 않는 판단(관리자 폐업 우선)은 호출하는 쪽이 한다.
	 *
	 * @return 휴업 상태 + 폐업일 없음
	 */
	public StoreClosureResult suspend() {
		return new StoreClosureResult(StoreStatus.SUSPENDED, null, false);
	}
}
