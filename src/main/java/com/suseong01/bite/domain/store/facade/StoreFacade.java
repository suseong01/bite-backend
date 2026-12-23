package com.suseong01.bite.domain.store.facade;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Component;

import com.suseong01.bite.domain.store.dto.StoreCardResponse;
import com.suseong01.bite.domain.store.dto.StoreLocation;
import com.suseong01.bite.domain.store.dto.StoreSpecialtyBackfillRequest;
import com.suseong01.bite.domain.store.dto.StoreSpecialtyBackfillResult;
import com.suseong01.bite.domain.store.dto.StoreSpecialtyCorrection;
import com.suseong01.bite.domain.store.dto.StoreSyncResult;
import com.suseong01.bite.domain.store.dto.StoreWishListItem;
import com.suseong01.bite.domain.store.dto.StoreWishPins;
import com.suseong01.bite.domain.store.dto.StoreWishRow;
import com.suseong01.bite.domain.store.service.StoreCardService;
import com.suseong01.bite.domain.store.service.StorePublicDataSyncService;
import com.suseong01.bite.domain.store.service.StoreQueryService;
import com.suseong01.bite.domain.store.service.StoreSpecialtyBackfillService;
import com.suseong01.bite.domain.store.service.StoreSpecialtyCorrectionService;
import com.suseong01.bite.domain.store.service.StoreSyncBaselineService;
import com.suseong01.bite.domain.store.service.StoreWishService;
import com.suseong01.bite.global.response.PageResponse;

import lombok.RequiredArgsConstructor;

/**
 * 다른 도메인(admin 배치, ranking 조회, review 보정)이 쓰는 store 도메인의 공개 진입점.
 * 업무 규칙은 Service 에 있고 여기서는 전달만 한다. FUNC-STORE-001, FUNC-RANKING-003, FUNC-COMMON-002
 */
@Component
@RequiredArgsConstructor
public class StoreFacade {

	private final StorePublicDataSyncService storePublicDataSyncService;
	private final StoreSyncBaselineService storeSyncBaselineService;
	private final StoreQueryService storeQueryService;
	private final StoreCardService storeCardService;
	private final StoreSpecialtyBackfillService storeSpecialtyBackfillService;
	private final StoreSpecialtyCorrectionService storeSpecialtyCorrectionService;
	private final StoreWishService storeWishService;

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
	 * 이미 적재된 가게의 특화 카테고리를 일괄 분류한다(dry-run·적용·되돌리기). FUNC-COMMON-002
	 * 배치 이력 기록은 호출하는 쪽이 한다.
	 */
	public StoreSpecialtyBackfillResult backfillSpecialtyCategories(StoreSpecialtyBackfillRequest request) {
		return storeSpecialtyBackfillService.backfill(request);
	}

	/**
	 * 리뷰 다수결로 정한 특화 카테고리를 반영한다(2차 보정). FUNC-COMMON-002
	 *
	 * @return 값이 바뀐 가게 수
	 */
	public int applySpecialtyCorrections(List<StoreSpecialtyCorrection> corrections) {
		return storeSpecialtyCorrectionService.apply(corrections);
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

	/**
	 * 가게 ID 목록의 가게 카드(storeCard). 가게 목록과 같은 조립 코드를 쓴다. FUNC-RANKING-003
	 * 폐업 가게도 {@code status=CLOSED} 로 포함하고, 없는 가게는 결과에서 빠진다. 가게 수와 관계없이 쿼리 수가 고정이다.
	 *
	 * @param storeIds 가게 ID 목록. 비어 있으면 빈 맵
	 */
	public Map<Long, StoreCardResponse> findCards(List<Long> storeIds) {
		return storeCardService.findCards(storeIds);
	}

	/**
	 * 가게별 최신 공개 사진 URL 최대 limit 장. 첫 장은 가게 카드의 대표 사진이다. FUNC-RANKING-003
	 * 사진이 없는 가게는 결과에서 빠진다. 가게 수와 관계없이 쿼리 1번이다.
	 *
	 * @param storeIds 가게 ID 목록. 비어 있으면 빈 맵
	 */
	public Map<Long, List<String>> findPhotoUrls(List<Long> storeIds, int limit) {
		return storeCardService.findPhotoUrls(storeIds, limit);
	}

	/** 가고 싶은 곳 저장. 이미 저장했으면 비어 있다. FUNC-MYP-001 */
	public Optional<StoreWishRow> createWish(Long memberId, Long storeId, String reason) {
		return storeWishService.create(memberId, storeId, reason);
	}

	/** 내 저장 목록 한 페이지. FUNC-MYP-003 */
	public PageResponse<StoreWishListItem> findWishPage(Long memberId, Integer categoryId, String keyword, String sort,
		Integer page, Integer size) {
		return storeWishService.findPage(memberId, categoryId, keyword, sort, page, size);
	}

	/** 내 저장의 메모 수정. 없거나 남의 저장이면 비어 있다. FUNC-MYP-002 */
	public Optional<StoreWishRow> updateWishReason(Long memberId, Long wishId, String reason) {
		return storeWishService.updateReason(memberId, wishId, reason);
	}

	/** 내 저장 해제. 없거나 남의 저장이면 false. FUNC-MYP-002 */
	public boolean deleteWish(Long memberId, Long wishId) {
		return storeWishService.delete(memberId, wishId);
	}

	/** 내 저장 지도 핀. FUNC-MYP-004 */
	public StoreWishPins findWishPins(Long memberId, Integer categoryId) {
		return storeWishService.findPins(memberId, categoryId);
	}
}
