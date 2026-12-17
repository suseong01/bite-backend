package com.suseong01.bite.domain.store.facade;

import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.stereotype.Component;

import com.suseong01.bite.domain.store.dto.StoreLocation;
import com.suseong01.bite.domain.store.dto.StoreSyncResult;
import com.suseong01.bite.domain.store.service.StorePublicDataSyncService;
import com.suseong01.bite.domain.store.service.StoreQueryService;
import com.suseong01.bite.domain.store.service.StoreSyncBaselineService;

import lombok.RequiredArgsConstructor;

/**
 * 다른 도메인(admin 배치)이 쓰는 store 도메인의 공개 진입점.
 * 업무 규칙은 Service 에 있고 여기서는 전달만 한다. FUNC-STORE-001
 */
@Component
@RequiredArgsConstructor
public class StoreFacade {

	private final StorePublicDataSyncService storePublicDataSyncService;
	private final StoreSyncBaselineService storeSyncBaselineService;
	private final StoreQueryService storeQueryService;

	/**
	 * 공공데이터 가게 변경분을 받아 {@code store}에 반영한다.
	 * 배치 이력({@code batch_job_history}) 기록과 실행 시점 결정은 호출하는 쪽이 한다.
	 *
	 * @param lastSuccessAt 마지막 성공 시각. {@code null}이면 전체를 받는다(최초 적재)
	 * @return 처리·신규·수정·폐업·실패·건너뜀 건수
	 */
	public StoreSyncResult syncStores(LocalDateTime lastSuccessAt) {
		return storePublicDataSyncService.syncStores(lastSuccessAt);
	}

	/**
	 * 가게 중 공공데이터 원본 갱신 시각({@code source_modified_at})의 최댓값.
	 * 동기화 성공 이력이 없을 때 변경분 기준으로 쓴다(초기 적재 데이터가 있으면 그 이후만 받기 위해).
	 *
	 * @return 가게가 하나도 없으면 {@code null}
	 */
	public LocalDateTime findLastSourceModifiedAt() {
		return storeSyncBaselineService.findLastSourceModifiedAt();
	}

	/**
	 * 리뷰 사진 위치 검증에 쓸 가게의 상태·좌표. FUNC-REVIEW-002
	 * 존재·폐업 판정과 좌표 없음(검증 면제)은 호출하는 쪽(review)이 수행한다.
	 *
	 * @return 없는 가게면 {@link Optional#empty()}
	 */
	public Optional<StoreLocation> findLocation(Long storeId) {
		return storeQueryService.findLocation(storeId);
	}
}
