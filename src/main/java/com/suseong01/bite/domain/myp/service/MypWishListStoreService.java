package com.suseong01.bite.domain.myp.service;

import java.time.ZoneId;
import java.util.List;

import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.common.facade.CommonFacade;
import com.suseong01.bite.domain.common.facade.CommonStorageFacade;
import com.suseong01.bite.domain.myp.dto.MypWishListDetailResponse;
import com.suseong01.bite.domain.myp.dto.MypWishListRow;
import com.suseong01.bite.domain.myp.dto.MypWishListStoreCondition;
import com.suseong01.bite.domain.myp.dto.MypWishListStoreResponse;
import com.suseong01.bite.domain.myp.dto.MypWishListStoreRow;
import com.suseong01.bite.domain.myp.exception.MypErrorCode;
import com.suseong01.bite.domain.myp.mapper.MypWishListMapper;
import com.suseong01.bite.domain.myp.mapper.MypWishListStoreMapper;
import com.suseong01.bite.domain.store.dto.StoreImageSource;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalErrorCode;
import com.suseong01.bite.global.response.PageResponse;
import com.suseong01.bite.global.security.MemberSanctionChecker;

import lombok.RequiredArgsConstructor;

/**
 * 저장 목록 상세 조회와 가게 담기·빼기. FUNC-MYP-012, API-MYP-015·018·019
 * 목록 소유자를 먼저 확인하고(없거나 남의 목록이면 WISH_LIST_NOT_FOUND), 담기는 내가 저장(wish)한 가게만 허용한다.
 */
@Service
@RequiredArgsConstructor
public class MypWishListStoreService {

	static final int DEFAULT_PAGE = 0;
	static final int DEFAULT_SIZE = 20;
	static final int MAX_SIZE = 50;
	static final int KEYWORD_MAX = 50;

	/** 한국 표준시. DB 벽시계 시각에 +09:00 을 붙일 때 쓴다 */
	private static final ZoneId KST = ZoneId.of("Asia/Seoul");

	private final MemberSanctionChecker memberSanctionChecker;
	private final MypWishListMapper wishListMapper;
	private final MypWishListStoreMapper storeMapper;
	private final CommonStorageFacade storageFacade;
	private final CommonFacade commonFacade;

	/**
	 * 목록 상세. 목록 확인 → 입력 검증 → 가게 한 페이지와 개수 조회. 쿼리 수는 가게 수와 관계없이 고정이다.
	 *
	 * @param categoryId 기본 카테고리 필터. 기본 카테고리가 아닌 ID 는 담긴 가게가 없어 빈 목록이 나온다
	 * @param keyword    가게 이름 검색어. 앞뒤 공백 제거 후 빈 문자열이면 검색하지 않는다
	 * @throws BusinessException {@code INVALID_INPUT}, {@code WISH_LIST_NOT_FOUND}
	 */
	public MypWishListDetailResponse detail(Long memberId, Long listId, Integer categoryId, String keyword,
		Integer page, Integer size) {
		requirePositive(listId);
		MypWishListStoreCondition condition = validate(categoryId, keyword, page, size);
		MypWishListRow list = requireOwned(listId, memberId);

		List<MypWishListStoreRow> rows = storeMapper.findPage(listId, condition.categoryId(), condition.keyword(),
			condition.offset(), condition.size());
		long totalCount = storeMapper.countFiltered(listId, condition.categoryId(), condition.keyword());
		List<MypWishListStoreResponse> items = rows.stream().map(this::toResponse).toList();
		return new MypWishListDetailResponse(list.getListId(), list.getName(), list.getMemo(), list.getStoreCount(),
			PageResponse.of(items, condition.page(), condition.size(), totalCount));
	}

	/**
	 * 내가 저장(wish)한 가게를 목록에 담는다. 이미 담겨 있어도 성공이다.
	 * 새 기록이라 제재 중인 회원은 막는다.
	 *
	 * @throws BusinessException {@code MEMBER_SANCTIONED}, {@code INVALID_INPUT}, {@code WISH_LIST_NOT_FOUND},
	 *                           {@code WISH_NOT_FOUND}(내가 저장하지 않은 가게, 없는 가게 포함)
	 */
	public void addStore(Long memberId, Long listId, Long storeId) {
		if (memberSanctionChecker.isSanctioned(memberId)) {
			throw new BusinessException(GlobalErrorCode.MEMBER_SANCTIONED);
		}
		requirePositive(listId);
		requirePositive(storeId);
		requireOwned(listId, memberId);
		Long wishId = storeMapper.findWishId(memberId, storeId)
			.orElseThrow(() -> new BusinessException(MypErrorCode.WISH_NOT_FOUND));
		storeMapper.insertItem(listId, wishId);
	}

	/**
	 * 목록에서 가게를 뺀다. 담겨 있지 않아도 성공이다(연속 클릭에 안전). 저장(wish)은 그대로다.
	 *
	 * @throws BusinessException {@code INVALID_INPUT}, {@code WISH_LIST_NOT_FOUND}
	 */
	public void removeStore(Long memberId, Long listId, Long storeId) {
		requirePositive(listId);
		requirePositive(storeId);
		requireOwned(listId, memberId);
		storeMapper.deleteItem(listId, memberId, storeId);
	}

	private MypWishListStoreCondition validate(Integer categoryId, String keyword, Integer page, Integer size) {
		int pageNumber = page == null ? DEFAULT_PAGE : page;
		int pageSize = size == null ? DEFAULT_SIZE : size;
		if (pageNumber < 0 || pageSize < 1 || pageSize > MAX_SIZE || (categoryId != null && categoryId <= 0)) {
			throw new BusinessException(GlobalErrorCode.INVALID_INPUT);
		}
		String trimmed = keyword == null ? null : keyword.strip();
		if (trimmed != null && trimmed.codePointCount(0, trimmed.length()) > KEYWORD_MAX) {
			throw new BusinessException(GlobalErrorCode.INVALID_INPUT);
		}
		return new MypWishListStoreCondition(categoryId, trimmed == null || trimmed.isEmpty() ? null : trimmed,
			pageNumber, pageSize);
	}

	/** 경로의 ID 는 1 이상 정수여야 한다 */
	private void requirePositive(Long id) {
		if (id == null || id <= 0) {
			throw new BusinessException(GlobalErrorCode.INVALID_INPUT);
		}
	}

	private MypWishListRow requireOwned(Long listId, Long memberId) {
		return wishListMapper.findByIdAndMember(listId, memberId)
			.orElseThrow(() -> new BusinessException(MypErrorCode.WISH_LIST_NOT_FOUND));
	}

	private MypWishListStoreResponse toResponse(MypWishListStoreRow row) {
		// 리뷰 사진이 없으면 저장된 TourAPI 사진을 쓴다(여기서는 새로 조회하지 않는다)
		String thumbnailUrl = row.getThumbnailKey() == null ? row.getTourImageUrl()
			: storageFacade.toUrl(row.getThumbnailKey());
		StoreImageSource thumbnailSource = thumbnailUrl == null ? null
			: row.getThumbnailKey() == null ? StoreImageSource.TOUR_API : StoreImageSource.REVIEW;
		return new MypWishListStoreResponse(row.getStoreId(), row.getName(), row.getCategoryName(),
			row.getRegionName(), commonFacade.findAreaName(row.getJibunAddress(), row.getRoadAddress()),
			row.getRoadAddress(), row.getLat(), row.getLng(), row.getWeightedScore(), thumbnailUrl,
			thumbnailSource,
			row.getStatus(), row.getWishId(), row.getReason(),
			row.getAddedAt().atZone(KST).toOffsetDateTime());
	}

}
