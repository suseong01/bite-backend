package com.suseong01.bite.domain.store.service;

import java.time.LocalDateTime;

import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.store.dto.StorePublicDataPage;
import com.suseong01.bite.domain.store.dto.StoreSyncResult;
import com.suseong01.bite.domain.store.dto.StoreSyncServiceType;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * 공공데이터 API에서 변경분을 페이지 단위로 받아 {@code store}에 반영한다. FUNC-STORE-001 3~7단계
 * 업종(일반음식점·휴게음식점·제과점영업)마다 페이지를 끝까지 받고, 페이지를 받을 때마다 바로 반영해서
 * 전체 건수를 한꺼번에 메모리에 올리지 않는다. 트랜잭션은 행 단위로 {@link StoreSyncService}가 관리한다.
 * API 장애로 도중에 실패하면 예외가 그대로 올라가며, 이미 반영한 건은 유지된다.
 * 배치 이력 기록과 실행 시점 결정은 호출하는 쪽(admin)이 한다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StorePublicDataSyncService {

	private final StorePublicDataClient storePublicDataClient;
	private final StoreSyncService storeSyncService;

	/**
	 * 마지막 성공 시각 이후의 변경분을 받아 반영한다.
	 *
	 * @param lastSuccessAt 마지막 성공 시각. {@code null}이면 전체를 받는다(최초 적재)
	 * @return 처리·신규·수정·폐업·실패·건너뜀 건수 합계
	 */
	public StoreSyncResult syncStores(LocalDateTime lastSuccessAt) {
		LocalDateTime syncedAt = LocalDateTime.now();
		StoreSyncResult total = StoreSyncResult.empty();

		for (StoreSyncServiceType serviceType : StoreSyncServiceType.values()) {
			total = total.plus(syncServiceType(serviceType, lastSuccessAt, syncedAt));
		}
		log.info("가게 동기화 완료 {}", total);
		return total;
	}

	private StoreSyncResult syncServiceType(StoreSyncServiceType serviceType, LocalDateTime lastSuccessAt,
		LocalDateTime syncedAt) {
		StoreSyncResult result = StoreSyncResult.empty();
		int received = 0;

		for (int pageNo = 1;; pageNo++) {
			StorePublicDataPage page = storePublicDataClient.fetchPage(serviceType, pageNo, lastSuccessAt);
			if (page.rows().isEmpty()) {
				break;
			}
			result = result.plus(storeSyncService.sync(page.rows(), syncedAt));
			received += page.rows().size();
			if (received >= page.totalCount()) {
				break;
			}
		}
		return result;
	}
}
