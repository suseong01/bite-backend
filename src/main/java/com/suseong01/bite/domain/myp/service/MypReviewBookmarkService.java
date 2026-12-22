package com.suseong01.bite.domain.myp.service;

import java.time.OffsetDateTime;

import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.myp.dto.MypReviewBookmarkItemResponse;
import com.suseong01.bite.domain.myp.dto.MypReviewBookmarkResponse;
import com.suseong01.bite.domain.myp.dto.MypReviewUnbookmarkResponse;
import com.suseong01.bite.domain.review.dto.ReviewBookmarkItem;
import com.suseong01.bite.domain.review.dto.ReviewCard;
import com.suseong01.bite.domain.review.facade.ReviewFacade;
import com.suseong01.bite.global.response.PageResponse;

import lombok.RequiredArgsConstructor;

/**
 * 리뷰 북마크 API 의 응답 조립. 데이터와 업무 규칙은 review 도메인에 있다. FUNC-MYP-005
 */
@Service
@RequiredArgsConstructor
public class MypReviewBookmarkService {

	private final ReviewFacade reviewFacade;

	public MypReviewBookmarkResponse add(Long memberId, Long reviewId) {
		OffsetDateTime bookmarkedAt = reviewFacade.addBookmark(memberId, reviewId);
		return new MypReviewBookmarkResponse(reviewId, true, bookmarkedAt);
	}

	public MypReviewUnbookmarkResponse remove(Long memberId, Long reviewId) {
		reviewFacade.removeBookmark(memberId, reviewId);
		return new MypReviewUnbookmarkResponse(reviewId, false);
	}

	public PageResponse<MypReviewBookmarkItemResponse> list(Long memberId, Integer page, Integer size) {
		PageResponse<ReviewBookmarkItem> result = reviewFacade.findBookmarkPage(memberId, page, size);
		return new PageResponse<>(result.items().stream().map(this::toItem).toList(), result.page(), result.size(),
			result.totalCount(), result.hasNext());
	}

	private MypReviewBookmarkItemResponse toItem(ReviewBookmarkItem item) {
		ReviewCard card = item.card();
		return new MypReviewBookmarkItemResponse(card.reviewId(), card.rating(), card.content(), card.menus(),
			card.photos(), card.createdAt(), card.reviewer(), card.store(), item.bookmarkedAt());
	}
}
