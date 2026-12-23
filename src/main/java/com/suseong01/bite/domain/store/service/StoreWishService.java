package com.suseong01.bite.domain.store.service;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.common.facade.CommonFacade;
import com.suseong01.bite.domain.store.dto.StoreCardResponse;
import com.suseong01.bite.domain.store.dto.StoreListSortDirection;
import com.suseong01.bite.domain.store.dto.StoreLocation;
import com.suseong01.bite.domain.store.dto.StoreStatus;
import com.suseong01.bite.domain.store.dto.StoreWishInsertRow;
import com.suseong01.bite.domain.store.dto.StoreWishListItem;
import com.suseong01.bite.domain.store.dto.StoreWishListRow;
import com.suseong01.bite.domain.store.dto.StoreWishPins;
import com.suseong01.bite.domain.store.dto.StoreWishRow;
import com.suseong01.bite.domain.store.dto.StoreWishSortField;
import com.suseong01.bite.domain.store.exception.StoreErrorCode;
import com.suseong01.bite.domain.store.mapper.StoreMapper;
import com.suseong01.bite.domain.store.mapper.StoreWishMapper;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalErrorCode;
import com.suseong01.bite.global.response.PageResponse;
import com.suseong01.bite.global.security.MemberSanctionChecker;

import lombok.RequiredArgsConstructor;

/**
 * 가고 싶은 곳 저장·목록·메모 수정·해제·지도 핀. FUNC-MYP-001~004
 * 중복 저장과 없는 저장은 빈 값·false 로 알리고, 에러 코드는 API 를 가진 myp 가 정한다.
 */
@Service
@RequiredArgsConstructor
public class StoreWishService {

	static final int DEFAULT_PAGE = 0;
	static final int DEFAULT_SIZE = 20;
	static final int MAX_SIZE = 50;
	static final int REASON_MAX = 200;
	static final int KEYWORD_MAX = 50;

	private final StoreWishMapper wishMapper;
	private final StoreMapper storeMapper;
	private final StoreCardService storeCardService;
	private final CommonFacade commonFacade;
	private final MemberSanctionChecker memberSanctionChecker;

	/**
	 * FUNC-MYP-001. 새 기록이라 제재 중인 회원은 막는다.
	 *
	 * @return 이미 저장한 가게(동시 요청 포함)면 비어 있다
	 * @throws BusinessException {@code MEMBER_SANCTIONED}, {@code INVALID_INPUT}, {@code STORE_NOT_FOUND},
	 *                           {@code STORE_CLOSED}
	 */
	public Optional<StoreWishRow> create(Long memberId, Long storeId, String reason) {
		if (memberSanctionChecker.isSanctioned(memberId)) {
			throw new BusinessException(GlobalErrorCode.MEMBER_SANCTIONED);
		}
		requirePositive(storeId);
		String normalized = normalizeReason(reason);
		StoreLocation store = storeMapper.findLocation(storeId);
		if (store == null) {
			throw new BusinessException(StoreErrorCode.STORE_NOT_FOUND);
		}
		if (store.getStatus() == StoreStatus.CLOSED) {
			throw new BusinessException(StoreErrorCode.STORE_CLOSED);
		}
		StoreWishInsertRow row = new StoreWishInsertRow(memberId, storeId, normalized);
		try {
			wishMapper.insert(row);
		} catch (DuplicateKeyException e) {
			return Optional.empty();
		}
		return wishMapper.findByIdAndMember(row.getId(), memberId);
	}

	/**
	 * FUNC-MYP-003. 폐업 가게도 포함한다. 가게 수와 관계없이 쿼리 수가 고정이다.
	 *
	 * @param keyword 가게 이름 검색어(부분 일치). 앞뒤 공백 제거 후 빈 문자열이면 검색하지 않는다
	 * @param sort {@code createdAt}·{@code weightedScore} 와 선택적인 {@code ,asc}·{@code ,desc}. 기본 createdAt,desc
	 * @throws BusinessException {@code INVALID_INPUT}, {@code INVALID_SORT}
	 */
	public PageResponse<StoreWishListItem> findPage(Long memberId, Integer categoryId, String keyword, String sort,
		Integer page, Integer size) {
		requireBaseCategory(categoryId);
		String word = normalizeKeyword(keyword);
		Sort parsed = parseSort(sort);
		int pageNumber = page == null ? DEFAULT_PAGE : page;
		int pageSize = size == null ? DEFAULT_SIZE : size;
		if (pageNumber < 0 || pageSize < 1 || pageSize > MAX_SIZE) {
			throw invalidInput();
		}
		List<StoreWishListRow> rows = wishMapper.findPage(memberId, categoryId, word, parsed.field(),
			parsed.direction(), (long) pageNumber * pageSize, pageSize);
		long totalCount = wishMapper.count(memberId, categoryId, word);
		Map<Long, StoreCardResponse> cards = storeCardService.findCards(
			rows.stream().map(StoreWishListRow::getStoreId).toList());
		List<StoreWishListItem> items = rows.stream()
			.map(row -> new StoreWishListItem(cards.get(row.getStoreId()), row.getWishId(), row.getReason(),
				row.getCreatedAt(), row.getLat(), row.getLng()))
			.toList();
		return PageResponse.of(items, pageNumber, pageSize, totalCount);
	}

	/**
	 * FUNC-MYP-002. null 이나 빈 문자열은 메모 삭제다. 폐업 가게의 저장도 고칠 수 있다.
	 *
	 * @return 없거나 남의 저장이면 비어 있다
	 * @throws BusinessException {@code INVALID_INPUT}
	 */
	public Optional<StoreWishRow> updateReason(Long memberId, Long wishId, String reason) {
		requirePositive(wishId);
		if (wishMapper.updateReason(wishId, memberId, normalizeReason(reason)) == 0) {
			return Optional.empty();
		}
		return wishMapper.findByIdAndMember(wishId, memberId);
	}

	/**
	 * FUNC-MYP-002
	 *
	 * @return 없거나 남의 저장이면 false
	 * @throws BusinessException {@code INVALID_INPUT}
	 */
	public boolean delete(Long memberId, Long wishId) {
		requirePositive(wishId);
		return wishMapper.delete(wishId, memberId) > 0;
	}

	/**
	 * FUNC-MYP-004. 페이징 없이 전부 돌려준다.
	 *
	 * @throws BusinessException {@code INVALID_INPUT}
	 */
	public StoreWishPins findPins(Long memberId, Integer categoryId) {
		requireBaseCategory(categoryId);
		return new StoreWishPins(wishMapper.findPins(memberId, categoryId),
			wishMapper.countWithoutCoordinates(memberId, categoryId));
	}

	private void requireBaseCategory(Integer categoryId) {
		if (categoryId != null && !commonFacade.isBaseCategory(categoryId)) {
			throw invalidInput();
		}
	}

	private void requirePositive(Long id) {
		if (id == null || id <= 0) {
			throw invalidInput();
		}
	}

	/** 앞뒤 공백을 지우고, 비었으면 null */
	private String normalizeReason(String reason) {
		if (reason == null) {
			return null;
		}
		String trimmed = reason.strip();
		if (trimmed.codePointCount(0, trimmed.length()) > REASON_MAX) {
			throw invalidInput();
		}
		return trimmed.isEmpty() ? null : trimmed;
	}

	/** 앞뒤 공백을 지우고, 비었으면 null(검색 안 함) */
	private String normalizeKeyword(String keyword) {
		if (keyword == null) {
			return null;
		}
		String trimmed = keyword.strip();
		if (trimmed.codePointCount(0, trimmed.length()) > KEYWORD_MAX) {
			throw invalidInput();
		}
		return trimmed.isEmpty() ? null : trimmed;
	}

	private Sort parseSort(String sort) {
		if (sort == null || sort.isBlank()) {
			return new Sort(StoreWishSortField.CREATED_AT, StoreListSortDirection.DESC);
		}
		String[] parts = sort.split(",", -1);
		if (parts.length > 2) {
			throw invalidSort();
		}
		StoreWishSortField field = switch (parts[0].strip()) {
			case "createdAt" -> StoreWishSortField.CREATED_AT;
			case "weightedScore" -> StoreWishSortField.WEIGHTED_SCORE;
			default -> throw invalidSort();
		};
		if (parts.length == 1) {
			return new Sort(field, StoreListSortDirection.DESC);
		}
		return switch (parts[1].strip().toLowerCase()) {
			case "asc" -> new Sort(field, StoreListSortDirection.ASC);
			case "desc" -> new Sort(field, StoreListSortDirection.DESC);
			default -> throw invalidSort();
		};
	}

	private BusinessException invalidInput() {
		return new BusinessException(GlobalErrorCode.INVALID_INPUT);
	}

	private BusinessException invalidSort() {
		return new BusinessException(GlobalErrorCode.INVALID_SORT);
	}

	private record Sort(StoreWishSortField field, StoreListSortDirection direction) {
	}
}
