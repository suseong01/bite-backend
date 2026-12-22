package com.suseong01.bite.domain.store.service;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.suseong01.bite.domain.common.facade.CommonFacade;
import com.suseong01.bite.domain.store.dto.StoreClosureResult;
import com.suseong01.bite.domain.store.dto.StoreGeocodeResult;
import com.suseong01.bite.domain.store.dto.StoreStatus;
import com.suseong01.bite.domain.store.dto.StoreSyncCurrentRow;
import com.suseong01.bite.domain.store.dto.StoreSyncOutcome;
import com.suseong01.bite.domain.store.dto.StoreSyncRow;
import com.suseong01.bite.domain.store.dto.StoreSyncServiceType;
import com.suseong01.bite.domain.store.dto.StoreSyncWriteRow;
import com.suseong01.bite.domain.store.mapper.StoreSyncMapper;

import lombok.RequiredArgsConstructor;

/**
 * 공공데이터 가게 한 행을 {@code store}에 반영한다(관리번호 기준 upsert). FUNC-STORE-001
 * 한 행이 한 트랜잭션이라 실패하면 그 행만 롤백된다. 행 목록 처리와 건수 집계는 {@link StoreSyncService}가 한다.
 * 좌표 변환(FUNC-STORE-010), 기본 카테고리·지역 지정(FUNC-COMMON-001, 003), 특화 카테고리 1차 지정(FUNC-COMMON-002),
 * 폐업·재영업·휴업(FUNC-STORE-002)을 함께 처리한다.
 */
@Service
@RequiredArgsConstructor
public class StoreSyncRowService {

	/** 휴게음식점 중 동기화 대상 업태 (FUNC-STORE-001 비고) */
	static final Set<String> REST_ALLOWED_UPTAE = Set.of(
		"커피숍", "다방", "전통찻집", "떡카페", "아이스크림", "과자점", "패스트푸드");

	/** 제과점영업은 업태와 관계없이 카페로 지정한다(카테고리 매핑 표의 "제과점영업" → 카페) */
	static final String BAKERY_UPTAE = "제과점영업";

	private static final String REPORT_PENDING = "PENDING";
	private static final String REPORT_ACCEPTED = "ACCEPTED";

	private final StoreSyncMapper storeSyncMapper;
	private final CommonFacade commonFacade;
	private final StoreGeocodeService storeGeocodeService;
	private final StoreClosureService storeClosureService;
	private final StoreSpecialtyDecider storeSpecialtyDecider;

	/**
	 * FUNC-STORE-001 4~7단계: 한 행을 반영하고 결과를 돌려준다.
	 *
	 * @param row 공공데이터 행
	 * @param syncedAt 이번 동기화 시각({@code store.synced_at})
	 */
	@Transactional
	public StoreSyncOutcome apply(StoreSyncRow row, LocalDateTime syncedAt) {
		if (!isTarget(row)) {
			return StoreSyncOutcome.SKIPPED;
		}
		if (isBlank(row.sourceKey()) || isBlank(row.name())) {
			return StoreSyncOutcome.FAILED;
		}

		String sourceKey = row.sourceKey().trim();
		Optional<StoreSyncCurrentRow> found = storeSyncMapper.findBySourceKey(sourceKey);

		// store에 없는 폐업 가게는 새로 넣지 않는다(실패 아님)
		if (row.isClosed() && found.isEmpty()) {
			return StoreSyncOutcome.SKIPPED;
		}

		Optional<Integer> regionId = commonFacade.findRegionId(row.roadAddress(), row.jibunAddress());
		if (regionId.isEmpty()) {
			return StoreSyncOutcome.FAILED;
		}

		String name = row.name().trim();
		int categoryId = commonFacade.findBaseCategoryId(uptaeForCategory(row));
		Integer currentSpecialtyId = found.map(StoreSyncCurrentRow::getSpecialtyCategoryId).orElse(null);
		Integer specialtyId = storeSpecialtyDecider.decide(currentSpecialtyId, sourceKey, name, categoryId);

		StoreSyncWriteRow.StoreSyncWriteRowBuilder write = StoreSyncWriteRow.builder()
			.sourceKey(sourceKey)
			.name(name)
			.categoryId(categoryId)
			.specialtyCategoryId(specialtyId)
			.updateSpecialty(!Objects.equals(currentSpecialtyId, specialtyId))
			.regionId(regionId.get())
			.roadAddress(trimToNull(row.roadAddress()))
			.jibunAddress(trimToNull(row.jibunAddress()))
			.phone(trimToNull(row.phone()))
			.srcX(row.srcX())
			.srcY(row.srcY())
			.sourceModifiedAt(row.sourceModifiedAt())
			.syncedAt(syncedAt);

		StoreGeocodeResult geocode = storeGeocodeService.convert(row.srcX(), row.srcY());
		write.lat(geocode.lat()).lng(geocode.lng()).geocodeStatus(geocode.status());

		if (found.isEmpty()) {
			storeSyncMapper.insertStore(write
				.status(row.isSuspended() ? StoreStatus.SUSPENDED : StoreStatus.OPEN)
				.updateLocation(true)
				.kakaoMatchPending(true)
				.build());
			return StoreSyncOutcome.INSERTED;
		}

		StoreSyncCurrentRow current = found.get();
		write.id(current.getId())
			// 관리자가 고친 좌표는 덮어쓰지 않는다(src_x·src_y만 갱신)
			.updateLocation(current.getLocationFixedAt() == null)
			.kakaoMatchPending(isAddressChanged(current, row));

		StoreSyncOutcome outcome = StoreSyncOutcome.UPDATED;
		if (row.isClosed()) {
			StoreClosureResult closure = close(current, row, syncedAt);
			write.status(closure.status()).closedAt(closure.closedAt());
			if (current.getStatus() != StoreStatus.CLOSED) {
				outcome = StoreSyncOutcome.CLOSED;
			}
		} else if (keepsAdminClosure(current)) {
			// 관리자 폐업 우선: 폐업 신고를 받아들여 닫은 가게는 공공데이터가 영업·휴업이어도 다시 열지 않는다
			write.status(current.getStatus()).closedAt(current.getClosedAt());
		} else {
			StoreClosureResult result = row.isSuspended() ? storeClosureService.suspend()
				: storeClosureService.reopen();
			write.status(result.status()).closedAt(result.closedAt());
		}

		storeSyncMapper.updateStore(write.build());
		return outcome;
	}

	/** FUNC-STORE-002: 폐업 전이. 대기 중 폐업 신고가 있으면 함께 ACCEPTED로 닫는다 */
	private StoreClosureResult close(StoreSyncCurrentRow current, StoreSyncRow row, LocalDateTime syncedAt) {
		boolean hasPendingReport = current.getStatus() != StoreStatus.CLOSED
			&& storeSyncMapper.existsClosureReport(current.getId(), REPORT_PENDING);
		StoreClosureResult closure = storeClosureService.close(current.getStatus(), current.getClosedAt(),
			row.closedDate() != null ? row.closedDate() : syncedAt.toLocalDate(), hasPendingReport);
		if (closure.acceptPendingReports()) {
			storeSyncMapper.acceptPendingClosureReports(current.getId(), syncedAt);
		}
		return closure;
	}

	private boolean keepsAdminClosure(StoreSyncCurrentRow current) {
		return current.getStatus() == StoreStatus.CLOSED
			&& storeSyncMapper.existsClosureReport(current.getId(), REPORT_ACCEPTED);
	}

	/** 일반음식점·제과점영업은 업태 전체, 휴게음식점은 허용 업태만 대상이다 */
	private static boolean isTarget(StoreSyncRow row) {
		if (row.serviceType() == null) {
			return false;
		}
		if (row.serviceType() != StoreSyncServiceType.REST_RESTAURANT) {
			return true;
		}
		return row.uptaeName() != null && REST_ALLOWED_UPTAE.contains(row.uptaeName().trim());
	}

	private static String uptaeForCategory(StoreSyncRow row) {
		return row.serviceType() == StoreSyncServiceType.BAKERY ? BAKERY_UPTAE : row.uptaeName();
	}

	private static boolean isAddressChanged(StoreSyncCurrentRow current, StoreSyncRow row) {
		return !Objects.equals(current.getRoadAddress(), trimToNull(row.roadAddress()))
			|| !Objects.equals(current.getJibunAddress(), trimToNull(row.jibunAddress()));
	}

	private static boolean isBlank(String value) {
		return value == null || value.isBlank();
	}

	private static String trimToNull(String value) {
		return isBlank(value) ? null : value.trim();
	}
}
