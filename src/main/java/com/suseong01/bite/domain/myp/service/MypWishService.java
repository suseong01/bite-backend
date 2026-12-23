package com.suseong01.bite.domain.myp.service;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;

import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.myp.dto.MypWishCreateRequest;
import com.suseong01.bite.domain.myp.dto.MypWishItemResponse;
import com.suseong01.bite.domain.myp.dto.MypWishPinResponse;
import com.suseong01.bite.domain.myp.dto.MypWishPinsResponse;
import com.suseong01.bite.domain.myp.dto.MypWishResponse;
import com.suseong01.bite.domain.myp.dto.MypWishUpdateRequest;
import com.suseong01.bite.domain.myp.dto.MypWishUpdateResponse;
import com.suseong01.bite.domain.myp.exception.MypErrorCode;
import com.suseong01.bite.domain.store.dto.StoreCardResponse;
import com.suseong01.bite.domain.store.dto.StoreWishListItem;
import com.suseong01.bite.domain.store.dto.StoreWishPins;
import com.suseong01.bite.domain.store.dto.StoreWishRow;
import com.suseong01.bite.domain.store.facade.StoreFacade;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalErrorCode;
import com.suseong01.bite.global.response.PageResponse;

import lombok.RequiredArgsConstructor;

/**
 * 가고 싶은 곳 API 의 응답 조립과 에러 변환. 데이터와 업무 규칙은 store 도메인에 있다. FUNC-MYP-001~004
 */
@Service
@RequiredArgsConstructor
public class MypWishService {

	/** 한국 표준시. DB 벽시계 시각에 +09:00 을 붙일 때 쓴다 */
	private static final ZoneId KST = ZoneId.of("Asia/Seoul");

	private final StoreFacade storeFacade;

	public MypWishResponse create(Long memberId, MypWishCreateRequest request) {
		StoreWishRow row = storeFacade.createWish(memberId, request.storeId(), request.reason())
			.orElseThrow(() -> new BusinessException(MypErrorCode.WISH_ALREADY_EXISTS));
		return new MypWishResponse(row.getWishId(), row.getStoreId(), row.getReason(), toOffset(row.getCreatedAt()));
	}

	public PageResponse<MypWishItemResponse> list(Long memberId, Integer categoryId, String keyword, String sort,
		Integer page, Integer size) {
		PageResponse<StoreWishListItem> result = storeFacade.findWishPage(memberId, categoryId, keyword, sort, page,
			size);
		return new PageResponse<>(result.items().stream().map(this::toItem).toList(), result.page(), result.size(),
			result.totalCount(), result.hasNext());
	}

	public MypWishUpdateResponse update(Long memberId, Long wishId, MypWishUpdateRequest request) {
		if (!request.isReasonSent()) {
			throw new BusinessException(GlobalErrorCode.INVALID_INPUT);
		}
		StoreWishRow row = storeFacade.updateWishReason(memberId, wishId, request.getReason())
			.orElseThrow(() -> new BusinessException(MypErrorCode.WISH_NOT_FOUND));
		return new MypWishUpdateResponse(row.getWishId(), row.getReason());
	}

	public void delete(Long memberId, Long wishId) {
		if (!storeFacade.deleteWish(memberId, wishId)) {
			throw new BusinessException(MypErrorCode.WISH_NOT_FOUND);
		}
	}

	public MypWishPinsResponse pins(Long memberId, Integer categoryId) {
		StoreWishPins pins = storeFacade.findWishPins(memberId, categoryId);
		return new MypWishPinsResponse(pins.items().stream()
			.map(pin -> new MypWishPinResponse(pin.getWishId(), pin.getStoreId(), pin.getName(), pin.getLat(),
				pin.getLng(), pin.getCategoryId(), pin.getStatus(), pin.getReason()))
			.toList(), pins.excludedCount());
	}

	private MypWishItemResponse toItem(StoreWishListItem item) {
		StoreCardResponse card = item.card();
		return new MypWishItemResponse(card.storeId(), card.name(), card.categoryName(), card.specialtyName(),
			card.regionName(), card.areaName(), card.roadAddress(), item.lat(), item.lng(), card.thumbnailUrl(),
			card.thumbnailSource(), card.weightedScore(), card.reviewCount(), card.status(), card.badges(), item.wishId(), item.reason(),
			toOffset(item.createdAt()));
	}

	private OffsetDateTime toOffset(LocalDateTime time) {
		return time.atZone(KST).toOffsetDateTime();
	}
}
