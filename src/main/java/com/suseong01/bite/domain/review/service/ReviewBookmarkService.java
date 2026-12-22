package com.suseong01.bite.domain.review.service;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.review.dto.ReviewBookmarkItem;
import com.suseong01.bite.domain.review.dto.ReviewBookmarkRow;
import com.suseong01.bite.domain.review.dto.ReviewCard;
import com.suseong01.bite.domain.review.exception.ReviewErrorCode;
import com.suseong01.bite.domain.review.mapper.ReviewBookmarkMapper;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalErrorCode;
import com.suseong01.bite.global.response.PageResponse;

import lombok.RequiredArgsConstructor;

/**
 * 리뷰 북마크 등록·해제·목록. FUNC-MYP-005
 * 북마크는 기록 작성이 아니라 제재 중인 회원도 허용한다.
 */
@Service
@RequiredArgsConstructor
public class ReviewBookmarkService {

	/** 한국 표준시. DB 벽시계 시각에 +09:00 을 붙일 때 쓴다 */
	private static final ZoneId KST = ZoneId.of("Asia/Seoul");

	private final ReviewBookmarkMapper bookmarkMapper;
	private final ReviewListValidator listValidator;
	private final ReviewCardAssembler cardAssembler;

	/**
	 * @return 처음 북마크한 시각
	 * @throws BusinessException {@code INVALID_INPUT}, {@code REVIEW_NOT_FOUND}(없음·숨김·탈퇴 회원)
	 */
	public OffsetDateTime add(Long memberId, Long reviewId) {
		requirePositive(reviewId);
		if (!bookmarkMapper.existsBookmarkable(reviewId)) {
			throw new BusinessException(ReviewErrorCode.REVIEW_NOT_FOUND);
		}
		bookmarkMapper.insert(memberId, reviewId);
		return bookmarkMapper.findCreatedAt(memberId, reviewId).atZone(KST).toOffsetDateTime();
	}

	/** 북마크가 없어도 성공이다. 숨김·삭제 리뷰도 정리할 수 있게 리뷰는 확인하지 않는다 */
	public void remove(Long memberId, Long reviewId) {
		requirePositive(reviewId);
		bookmarkMapper.delete(memberId, reviewId);
	}

	/** @throws BusinessException page·size 오류는 {@code INVALID_INPUT} */
	public PageResponse<ReviewBookmarkItem> findPage(Long memberId, Integer page, Integer size) {
		ReviewListValidator.ParsedPage request = listValidator.parsePage(page, size);
		List<ReviewBookmarkRow> rows = bookmarkMapper.findPage(memberId, (long) request.page() * request.size(),
			request.size());
		long totalCount = bookmarkMapper.count(memberId);
		Map<Long, ReviewCard> cards = cardAssembler.assemble(rows);
		List<ReviewBookmarkItem> items = rows.stream()
			.map(row -> new ReviewBookmarkItem(cards.get(row.getReviewId()),
				row.getBookmarkedAt().atZone(KST).toOffsetDateTime()))
			.toList();
		return PageResponse.of(items, request.page(), request.size(), totalCount);
	}

	private void requirePositive(Long id) {
		if (id == null || id <= 0) {
			throw new BusinessException(GlobalErrorCode.INVALID_INPUT);
		}
	}
}
