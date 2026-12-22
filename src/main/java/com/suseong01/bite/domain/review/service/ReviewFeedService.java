package com.suseong01.bite.domain.review.service;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.common.facade.CommonFacade;
import com.suseong01.bite.domain.review.dto.ReviewCard;
import com.suseong01.bite.domain.review.dto.ReviewFeedItem;
import com.suseong01.bite.domain.review.dto.ReviewListRow;
import com.suseong01.bite.domain.review.dto.ReviewLiveResponse;
import com.suseong01.bite.domain.review.mapper.ReviewListMapper;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalErrorCode;
import com.suseong01.bite.global.response.PageResponse;

import lombok.RequiredArgsConstructor;

/**
 * 모든 가게의 공개 리뷰를 보여 주는 전체 피드와 홈 실시간 리뷰 띠. FUNC-REVIEW-006, FUNC-REVIEW-008
 */
@Service
@RequiredArgsConstructor
public class ReviewFeedService {

	static final int MAX_LIVE_LIMIT = 20;

	private final CommonFacade commonFacade;
	private final ReviewListValidator validator;
	private final ReviewListMapper reviewListMapper;
	private final ReviewCardAssembler cardAssembler;

	/**
	 * 최신순 전체 피드. FUNC-REVIEW-006
	 *
	 * @param memberId   로그인 회원 ID. 비회원이면 null
	 * @param categoryId 가게 기본 카테고리. 없으면 전체
	 * @throws BusinessException 기본 카테고리가 아닌 categoryId, page·size 범위 오류는 {@code INVALID_INPUT}
	 */
	public PageResponse<ReviewFeedItem> feed(Long memberId, Integer categoryId, Integer page, Integer size) {
		ReviewListValidator.ParsedPage request = validator.parsePage(page, size);
		if (categoryId != null && !commonFacade.isBaseCategory(categoryId)) {
			throw new BusinessException(GlobalErrorCode.INVALID_INPUT);
		}

		long offset = (long) request.page() * request.size();
		List<ReviewListRow> rows = reviewListMapper.findFeed(categoryId, offset, request.size());
		long totalCount = reviewListMapper.countFeed(categoryId);
		Map<Long, ReviewCard> cards = cardAssembler.assemble(rows);
		Set<Long> bookmarked = cardAssembler.findBookmarked(memberId, rows);

		List<ReviewFeedItem> items = rows.stream()
			.map(row -> toItem(cards.get(row.getReviewId()), memberId, row, bookmarked))
			.toList();
		return PageResponse.of(items, request.page(), request.size(), totalCount);
	}

	/**
	 * after 보다 새 리뷰를 최신순으로 limit 개까지. FUNC-REVIEW-008
	 *
	 * @param after 마지막으로 받은 리뷰 ID. 없으면 최신부터
	 * @param limit 없으면 20
	 * @throws BusinessException after 가 1 미만이거나 limit 이 1~20 밖이면 {@code INVALID_INPUT}
	 */
	public ReviewLiveResponse live(Long after, Integer limit) {
		int count = limit == null ? MAX_LIVE_LIMIT : limit;
		if ((after != null && after < 1) || count < 1 || count > MAX_LIVE_LIMIT) {
			throw new BusinessException(GlobalErrorCode.INVALID_INPUT);
		}
		List<ReviewListRow> rows = reviewListMapper.findLive(after, count);
		Map<Long, ReviewCard> cards = cardAssembler.assemble(rows);
		List<ReviewCard> items = rows.stream().map(row -> cards.get(row.getReviewId())).toList();
		// id 내림차순이라 첫 행이 가장 큰 ID 다
		Long lastId = rows.isEmpty() ? after : rows.get(0).getReviewId();
		return new ReviewLiveResponse(items, lastId);
	}

	private ReviewFeedItem toItem(ReviewCard card, Long memberId, ReviewListRow row, Set<Long> bookmarked) {
		return new ReviewFeedItem(
			card.reviewId(),
			card.rating(),
			card.content(),
			card.menus(),
			card.photos(),
			card.createdAt(),
			card.reviewer(),
			card.store(),
			bookmarked.contains(row.getReviewId()),
			memberId != null && memberId.equals(row.getMemberId()));
	}
}
