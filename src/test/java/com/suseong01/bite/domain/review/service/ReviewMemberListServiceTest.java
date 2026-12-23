package com.suseong01.bite.domain.review.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.suseong01.bite.domain.auth.facade.AuthFacade;
import com.suseong01.bite.domain.common.facade.CommonStorageFacade;
import com.suseong01.bite.domain.review.dto.ReviewFeedItem;
import com.suseong01.bite.domain.review.dto.ReviewListRow;
import com.suseong01.bite.domain.review.exception.ReviewErrorCode;
import com.suseong01.bite.domain.review.mapper.ReviewListMapper;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.response.PageResponse;

/**
 * 리뷰어 리뷰 목록 서비스. FUNC-FOLLOW-003
 */
class ReviewMemberListServiceTest {

	private AuthFacade authFacade;
	private ReviewListMapper mapper;
	private ReviewMemberListService service;

	@BeforeEach
	void setUp() {
		authFacade = mock(AuthFacade.class);
		mapper = mock(ReviewListMapper.class);
		service = new ReviewMemberListService(authFacade, new ReviewListValidator(), mapper,
			new ReviewCardAssembler(mapper, mock(CommonStorageFacade.class)));
	}

	@Test
	@DisplayName("본인 프로필이면 mine=true 이고 북마크 여부를 채운다")
	void ownReviews() {
		when(authFacade.isActiveMember(7L)).thenReturn(true);
		when(mapper.findByMember(7L, 0, 20)).thenReturn(List.of(ReviewListRow.builder()
			.reviewId(1L).rating(new BigDecimal("4.5")).content("진하다")
			.createdAt(LocalDateTime.of(2026, 12, 6, 16, 10))
			.memberId(7L).nickname("나").storeId(3L).storeName("가게").build()));
		when(mapper.countByMember(7L)).thenReturn(1L);
		when(mapper.findBookmarkedReviewIds(7L, List.of(1L))).thenReturn(List.of(1L));

		PageResponse<ReviewFeedItem> result = service.list(7L, 7L, null, null);

		assertThat(result.items()).extracting(ReviewFeedItem::mine).containsExactly(true);
		assertThat(result.items()).extracting(ReviewFeedItem::bookmarked).containsExactly(true);
	}

	@Test
	@DisplayName("없거나 탈퇴한 회원은 MEMBER_NOT_FOUND 이고 리뷰를 읽지 않는다 (AC-FOLLOW-003-02)")
	void unknownMember() {
		assertThatThrownBy(() -> service.list(null, 99L, null, null))
			.isInstanceOfSatisfying(BusinessException.class,
				e -> assertThat(e.getErrorCode()).isEqualTo(ReviewErrorCode.MEMBER_NOT_FOUND));
		verifyNoInteractions(mapper);
	}
}
