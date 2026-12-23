package com.suseong01.bite.domain.review.service;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.review.dto.ReviewCard;
import com.suseong01.bite.domain.review.dto.ReviewListCondition;
import com.suseong01.bite.domain.review.dto.ReviewListItem;
import com.suseong01.bite.domain.review.dto.ReviewListRow;
import com.suseong01.bite.domain.review.exception.ReviewErrorCode;
import com.suseong01.bite.domain.review.mapper.ReviewListMapper;
import com.suseong01.bite.domain.store.facade.StoreFacade;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.response.PageResponse;

import lombok.RequiredArgsConstructor;

/**
 * 가게별 리뷰 목록. 가게 확인 → 입력 검증 → 한 페이지 조회 → 메뉴·사진·전문 분야·북마크를 한 번씩 조회해 붙이기. FUNC-REVIEW-005
 * 리뷰 수와 관계없이 쿼리 수가 고정이다(N+1 방지). 비회원도 쓰며, 로그인했을 때만 bookmarked·mine 을 채운다.
 */
@Service
@RequiredArgsConstructor
public class ReviewListService {

	private final StoreFacade storeFacade;
	private final ReviewListValidator validator;
	private final ReviewListMapper reviewListMapper;
	private final ReviewCardAssembler cardAssembler;

	/**
	 * @param memberId 로그인 회원 ID. 비회원이면 null
	 * @param sort     예: {@code weight,desc}. 없으면 {@code createdAt,desc}
	 * @param page     없으면 0
	 * @param size     없으면 20
	 * @throws BusinessException 없는 가게는 {@link ReviewErrorCode#STORE_NOT_FOUND}(폐업 가게는 조회된다),
	 *                           정렬·페이지 오류는 {@code INVALID_SORT}·{@code INVALID_INPUT}
	 */
	public PageResponse<ReviewListItem> list(Long memberId, Long storeId, String sort, Integer page, Integer size) {
		// 명세 흐름 순서: 가게 존재 확인 → 입력 검증
		storeFacade.findLocation(storeId).orElseThrow(() -> new BusinessException(ReviewErrorCode.STORE_NOT_FOUND));
		ReviewListCondition condition = validator.validate(storeId, memberId, sort, page, size);

		List<ReviewListRow> rows = reviewListMapper.findPage(condition.storeId(), condition.sortField(),
			condition.sortDirection(), condition.offset(), condition.size());
		long totalCount = reviewListMapper.countByStore(condition.storeId());
		Map<Long, ReviewCard> cards = cardAssembler.assemble(rows);
		Set<Long> bookmarked = cardAssembler.findBookmarked(memberId, rows);

		List<ReviewListItem> items = rows.stream()
			.map(row -> toItem(cards.get(row.getReviewId()), row, memberId, bookmarked))
			.toList();
		return PageResponse.of(items, condition.page(), condition.size(), totalCount);
	}

	private ReviewListItem toItem(ReviewCard card, ReviewListRow row, Long memberId, Set<Long> bookmarked) {
		return new ReviewListItem(
			card.reviewId(),
			card.rating(),
			card.content(),
			card.menus(),
			card.photos(),
			card.createdAt(),
			card.reviewer(),
			card.store(),
			row.getWeight(),
			bookmarked.contains(row.getReviewId()),
			memberId != null && memberId.equals(row.getMemberId()));
	}
}
