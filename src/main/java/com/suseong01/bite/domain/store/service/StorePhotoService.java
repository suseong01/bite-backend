package com.suseong01.bite.domain.store.service;

import java.time.ZoneId;
import java.util.List;

import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.common.facade.CommonStorageFacade;
import com.suseong01.bite.domain.store.dto.StorePhotoCondition;
import com.suseong01.bite.domain.store.dto.StorePhotoResponse;
import com.suseong01.bite.domain.store.dto.StorePhotoRow;
import com.suseong01.bite.domain.store.exception.StoreErrorCode;
import com.suseong01.bite.domain.store.mapper.StorePhotoMapper;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.response.PageResponse;

import lombok.RequiredArgsConstructor;

/**
 * 가게 사진 더보기 조회. FUNC-STORE-017
 * 가게 사진은 따로 올리지 않고 공개 리뷰(VISIBLE, 작성자 ACTIVE)의 사진만 모아 보여 준다. 폐업 가게도 조회된다.
 * 인증이 필요 없다. URL 은 저장하지 않고 응답할 때 S3 키로 만든다.
 */
@Service
@RequiredArgsConstructor
public class StorePhotoService {

	/** 한국 표준시. DB 벽시계 시각에 +09:00 을 붙일 때 쓴다 */
	private static final ZoneId KST = ZoneId.of("Asia/Seoul");

	private final StoreQueryService storeQueryService;
	private final StorePhotoValidator validator;
	private final StorePhotoMapper storePhotoMapper;
	private final CommonStorageFacade storageFacade;

	/**
	 * @param page 없으면 0
	 * @param size 없으면 20
	 * @throws BusinessException 없는 가게는 {@link StoreErrorCode#STORE_NOT_FOUND},
	 *                           가게 ID·페이지 오류는 {@code INVALID_INPUT}
	 */
	public PageResponse<StorePhotoResponse> list(Long storeId, Integer page, Integer size) {
		// 명세 흐름 순서: 가게 존재 확인 → 페이지 검증. 가게 ID 형식(1 이상)만 DB 를 보기 전에 거른다
		validator.validateStoreId(storeId);
		storeQueryService.findLocation(storeId)
			.orElseThrow(() -> new BusinessException(StoreErrorCode.STORE_NOT_FOUND));
		StorePhotoCondition condition = validator.validate(storeId, page, size);

		List<StorePhotoRow> rows = storePhotoMapper.findPhotos(condition);
		long totalCount = storePhotoMapper.countPhotos(condition);
		List<StorePhotoResponse> items = rows.stream().map(this::toResponse).toList();
		return PageResponse.of(items, condition.page(), condition.size(), totalCount);
	}

	private StorePhotoResponse toResponse(StorePhotoRow row) {
		return new StorePhotoResponse(
			row.getPhotoId(),
			storageFacade.toUrl(row.getImageKey()),
			row.getReviewId(),
			row.getSortOrder(),
			row.getCreatedAt().atZone(KST).toOffsetDateTime());
	}
}
