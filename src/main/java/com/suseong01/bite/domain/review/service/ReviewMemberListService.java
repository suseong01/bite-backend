package com.suseong01.bite.domain.review.service;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.auth.facade.AuthFacade;
import com.suseong01.bite.domain.review.dto.ReviewCard;
import com.suseong01.bite.domain.review.dto.ReviewFeedItem;
import com.suseong01.bite.domain.review.dto.ReviewListRow;
import com.suseong01.bite.domain.review.exception.ReviewErrorCode;
import com.suseong01.bite.domain.review.mapper.ReviewListMapper;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalErrorCode;
import com.suseong01.bite.global.response.PageResponse;

import lombok.RequiredArgsConstructor;

/**
 * 리뷰어 프로필의 공개 리뷰 목록. FUNC-FOLLOW-003
 */
@Service
@RequiredArgsConstructor
public class ReviewMemberListService {

	private final AuthFacade authFacade;
	private final ReviewListValidator validator;
	private final ReviewListMapper reviewListMapper;
	private final ReviewCardAssembler cardAssembler;

	/**
	 * @param myId     로그인 회원 ID. 비회원이면 null
	 * @param memberId 리뷰어 회원 ID
	 * @throws BusinessException 없거나 탈퇴한 회원은 {@code MEMBER_NOT_FOUND}
	 */
	public PageResponse<ReviewFeedItem> list(Long myId, Long memberId, Integer page, Integer size) {
		ReviewListValidator.ParsedPage request = validator.parsePage(page, size);
		if (memberId < 1) {
			throw new BusinessException(GlobalErrorCode.INVALID_INPUT);
		}
		if (!authFacade.isActiveMember(memberId)) {
			throw new BusinessException(ReviewErrorCode.MEMBER_NOT_FOUND);
		}

		long offset = (long) request.page() * request.size();
		List<ReviewListRow> rows = reviewListMapper.findByMember(memberId, offset, request.size());
		long totalCount = reviewListMapper.countByMember(memberId);
		Map<Long, ReviewCard> cards = cardAssembler.assemble(rows);
		Set<Long> bookmarked = cardAssembler.findBookmarked(myId, rows);

		List<ReviewFeedItem> items = rows.stream()
			.map(row -> ReviewFeedItem.of(cards.get(row.getReviewId()), bookmarked.contains(row.getReviewId()),
				memberId.equals(myId)))
			.toList();
		return PageResponse.of(items, request.page(), request.size(), totalCount);
	}
}
