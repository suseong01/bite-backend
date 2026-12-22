package com.suseong01.bite.domain.review.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.common.facade.CommonFacade;
import com.suseong01.bite.domain.review.dto.ReviewCard;
import com.suseong01.bite.domain.review.dto.ReviewMyItem;
import com.suseong01.bite.domain.review.dto.ReviewMyListCondition;
import com.suseong01.bite.domain.review.dto.ReviewMyRow;
import com.suseong01.bite.domain.review.mapper.ReviewListMapper;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalErrorCode;
import com.suseong01.bite.global.response.PageResponse;

import lombok.RequiredArgsConstructor;

/**
 * 내가 쓴 리뷰 목록. 숨김 리뷰도 상태와 함께 보여 준다. FUNC-REVIEW-009
 */
@Service
@RequiredArgsConstructor
public class ReviewMyListService {

	private final CommonFacade commonFacade;
	private final ReviewMyListValidator validator;
	private final ReviewListMapper reviewListMapper;
	private final ReviewCardAssembler cardAssembler;

	/**
	 * @param memberId 로그인 회원 ID. 이 회원의 리뷰만 읽는다
	 * @throws BusinessException 필터·페이지 오류는 {@code INVALID_INPUT}, 허용하지 않는 정렬은 {@code INVALID_SORT}
	 */
	public PageResponse<ReviewMyItem> list(Long memberId, Integer year, Integer categoryId, BigDecimal ratingMin,
		BigDecimal ratingMax, String sort, Integer page, Integer size) {
		ReviewMyListCondition condition = validator.validate(memberId, year, categoryId, ratingMin, ratingMax, sort,
			page, size);
		if (categoryId != null && !commonFacade.isBaseCategory(categoryId)) {
			throw new BusinessException(GlobalErrorCode.INVALID_INPUT);
		}

		List<ReviewMyRow> rows = reviewListMapper.findMine(condition);
		long totalCount = reviewListMapper.countMine(condition);
		Map<Long, ReviewCard> cards = cardAssembler.assemble(rows);

		List<ReviewMyItem> items = rows.stream()
			.map(row -> toItem(cards.get(row.getReviewId()), row))
			.toList();
		return PageResponse.of(items, condition.page(), condition.size(), totalCount);
	}

	private ReviewMyItem toItem(ReviewCard card, ReviewMyRow row) {
		return new ReviewMyItem(
			card.reviewId(),
			card.rating(),
			card.content(),
			card.menus(),
			card.photos(),
			card.createdAt(),
			card.reviewer(),
			new ReviewMyItem.Store(row.getStoreId(), row.getStoreName(), row.getCategoryName(), row.getRegionName(),
				commonFacade.findAreaName(row.getJibunAddress(), row.getRoadAddress()), row.getStoreStatus(), row.getLat(), row.getLng()),
			row.getStatus());
	}
}
