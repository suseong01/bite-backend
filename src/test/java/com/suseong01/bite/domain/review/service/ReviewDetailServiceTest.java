package com.suseong01.bite.domain.review.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.suseong01.bite.domain.common.facade.CommonStorageFacade;
import com.suseong01.bite.domain.review.dto.LocationVerifiedBy;
import com.suseong01.bite.domain.review.dto.ReviewDetailResponse;
import com.suseong01.bite.domain.review.dto.ReviewDetailRow;
import com.suseong01.bite.domain.review.dto.ReviewPhotoRow;
import com.suseong01.bite.domain.review.dto.ReviewStatus;
import com.suseong01.bite.domain.review.exception.ReviewErrorCode;
import com.suseong01.bite.domain.review.mapper.ReviewMapper;
import com.suseong01.bite.domain.review.mapper.ReviewPhotoMapper;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.ErrorCode;
import com.suseong01.bite.global.exception.GlobalErrorCode;

/**
 * 리뷰 상세 서비스. 노출 규칙(숨김·탈퇴 회원), bookmarked·mine, 응답 조립, 비회원 북마크 쿼리 생략. FUNC-REVIEW-003
 * 매퍼·facade 는 mock 이다. SQL 결과는 ReviewMapperTest 가 맡는다.
 */
class ReviewDetailServiceTest {

	private static final long REVIEW_ID = 880L;
	private static final long AUTHOR = 7L;
	private static final long OTHER = 12L;
	private static final long ADMIN_ID = 1L;

	private ReviewMapper reviewMapper;
	private ReviewPhotoMapper photoMapper;
	private ReviewDetailService service;

	@BeforeEach
	void setUp() {
		reviewMapper = mock(ReviewMapper.class);
		photoMapper = mock(ReviewPhotoMapper.class);
		CommonStorageFacade storageFacade = mock(CommonStorageFacade.class);
		when(storageFacade.toUrl(any())).thenAnswer(inv -> "https://cdn.bite.example/" + inv.getArgument(0));
		when(reviewMapper.findMenuNames(REVIEW_ID)).thenReturn(List.of("시오라멘"));
		when(reviewMapper.findExpertCategoryNames(AUTHOR)).thenReturn(List.of("일식"));
		when(photoMapper.findByReviewId(REVIEW_ID))
			.thenReturn(List.of(new ReviewPhotoRow(7001L, "reviews/2026/12/a.jpg", 1)));
		service = new ReviewDetailService(reviewMapper, photoMapper, storageFacade);
	}

	private void reviewIs(ReviewStatus status, boolean withdrawn) {
		when(reviewMapper.findDetailById(REVIEW_ID)).thenReturn(ReviewDetailRow.builder()
			.reviewId(REVIEW_ID)
			.rating(new BigDecimal("4.3"))
			.content("국물이 진하다")
			.specialtyCategoryId(21)
			.specialtyCategoryName("라멘")
			.locationVerifiedBy(LocationVerifiedBy.GPS)
			.status(status)
			.createdAt(LocalDateTime.of(2026, 12, 10, 14, 20))
			.updatedAt(LocalDateTime.of(2026, 12, 11, 9, 2))
			.weight(new BigDecimal("2.150"))
			.memberId(AUTHOR)
			.nickname("라멘러버")
			.memberWithdrawn(withdrawn)
			.storeId(1024L)
			.storeName("멘야하나비 홍대점")
			.build());
	}

	private void assertNotFound(Long memberId, String role) {
		assertThatThrownBy(() -> service.get(memberId, role, REVIEW_ID))
			.isInstanceOf(BusinessException.class)
			.extracting(e -> ((BusinessException) e).getErrorCode())
			.isEqualTo((ErrorCode) ReviewErrorCode.REVIEW_NOT_FOUND);
	}

	@Test
	@DisplayName("공개 리뷰는 비회원에게도 보이고 bookmarked·mine 은 false 이며 북마크 쿼리를 부르지 않는다")
	void visibleToAnonymous() {
		reviewIs(ReviewStatus.VISIBLE, false);

		ReviewDetailResponse response = service.get(null, null, REVIEW_ID);

		assertThat(response.reviewId()).isEqualTo(REVIEW_ID);
		assertThat(response.rating()).isEqualByComparingTo("4.3");
		assertThat(response.menus()).containsExactly("시오라멘");
		assertThat(response.photos()).singleElement().satisfies(p -> {
			assertThat(p.photoId()).isEqualTo(7001L);
			assertThat(p.url()).isEqualTo("https://cdn.bite.example/reviews/2026/12/a.jpg");
			assertThat(p.sortOrder()).isEqualTo(1);
		});
		assertThat(response.createdAt().toString()).isEqualTo("2026-12-10T14:20+09:00");
		assertThat(response.updatedAt().toString()).isEqualTo("2026-12-11T09:02+09:00");
		assertThat(response.reviewer().nickname()).isEqualTo("라멘러버");
		assertThat(response.reviewer().profileImageUrl()).isNull();
		assertThat(response.reviewer().expertCategories()).containsExactly("일식");
		assertThat(response.store().name()).isEqualTo("멘야하나비 홍대점");
		assertThat(response.specialtyCategoryId()).isEqualTo(21);
		assertThat(response.specialtyCategoryName()).isEqualTo("라멘");
		assertThat(response.locationVerifiedBy()).isEqualTo(LocationVerifiedBy.GPS);
		assertThat(response.status()).isEqualTo(ReviewStatus.VISIBLE);
		assertThat(response.weight()).isEqualByComparingTo("2.150");
		assertThat(response.bookmarked()).isFalse();
		assertThat(response.mine()).isFalse();
		verify(reviewMapper, never()).existsBookmark(anyLong(), anyLong());
	}

	@Test
	@DisplayName("로그인 회원이면 북마크 여부를 채우고 작성자 본인이면 mine 이 true 이다")
	void bookmarkedAndMine() {
		reviewIs(ReviewStatus.VISIBLE, false);
		when(reviewMapper.existsBookmark(OTHER, REVIEW_ID)).thenReturn(true);

		ReviewDetailResponse asOther = service.get(OTHER, "USER", REVIEW_ID);
		ReviewDetailResponse asAuthor = service.get(AUTHOR, "USER", REVIEW_ID);

		assertThat(asOther.bookmarked()).isTrue();
		assertThat(asOther.mine()).isFalse();
		assertThat(asAuthor.bookmarked()).isFalse();
		assertThat(asAuthor.mine()).isTrue();
	}

	@Test
	@DisplayName("숨김 리뷰는 비회원·타인에게 REVIEW_NOT_FOUND 이다 (AC-REVIEW-003-05)")
	void hiddenNotFoundForOthers() {
		reviewIs(ReviewStatus.HIDDEN, false);

		assertNotFound(null, null);
		assertNotFound(OTHER, "USER");
	}

	@Test
	@DisplayName("숨김 리뷰는 작성자에게 status=HIDDEN 으로 보인다 (AC-REVIEW-003-05)")
	void hiddenVisibleToAuthor() {
		reviewIs(ReviewStatus.HIDDEN, false);

		ReviewDetailResponse response = service.get(AUTHOR, "USER", REVIEW_ID);

		assertThat(response.status()).isEqualTo(ReviewStatus.HIDDEN);
		assertThat(response.mine()).isTrue();
	}

	@Test
	@DisplayName("숨김 리뷰는 반영도 행이 남아 있어도 weight 를 null 로 내리고, 공개 리뷰는 그대로 내린다")
	void hiddenReviewWeightIsNull() {
		reviewIs(ReviewStatus.HIDDEN, false);
		assertThat(service.get(AUTHOR, "USER", REVIEW_ID).weight()).isNull();
		assertThat(service.get(ADMIN_ID, "ADMIN", REVIEW_ID).weight()).isNull();

		reviewIs(ReviewStatus.VISIBLE, false);
		assertThat(service.get(AUTHOR, "USER", REVIEW_ID).weight()).isEqualByComparingTo("2.150");
	}

	@Test
	@DisplayName("숨김 리뷰는 관리자에게도 보이고 mine 은 false 이다")
	void hiddenVisibleToAdmin() {
		reviewIs(ReviewStatus.HIDDEN, false);

		ReviewDetailResponse response = service.get(ADMIN_ID, "ADMIN", REVIEW_ID);

		assertThat(response.status()).isEqualTo(ReviewStatus.HIDDEN);
		assertThat(response.mine()).isFalse();
	}

	@Test
	@DisplayName("탈퇴 회원의 리뷰는 작성자·관리자를 포함해 아무에게도 보이지 않는다")
	void withdrawnMemberReviewHiddenFromEveryone() {
		reviewIs(ReviewStatus.VISIBLE, true);

		assertNotFound(null, null);
		assertNotFound(OTHER, "USER");
		assertNotFound(AUTHOR, "USER");
		assertNotFound(ADMIN_ID, "ADMIN");
	}

	@Test
	@DisplayName("없는 리뷰는 REVIEW_NOT_FOUND 이다")
	void missingReview() {
		when(reviewMapper.findDetailById(REVIEW_ID)).thenReturn(null);

		assertNotFound(OTHER, "USER");
	}

	@Test
	@DisplayName("reviewId 가 1 미만이면 INVALID_INPUT 이고 DB 를 부르지 않는다")
	void invalidReviewId() {
		for (Long invalid : new Long[] {0L, -1L}) {
			assertThatThrownBy(() -> service.get(OTHER, "USER", invalid))
				.isInstanceOf(BusinessException.class)
				.extracting(e -> ((BusinessException) e).getErrorCode())
				.isEqualTo((ErrorCode) GlobalErrorCode.INVALID_INPUT);
		}
		verify(reviewMapper, never()).findDetailById(anyLong());
	}

	@Test
	@DisplayName("수정 직후 응답용 조립은 노출 규칙 없이 숨김 리뷰도 만들고, 없으면 서버 오류이다")
	void buildAfterUpdate() {
		reviewIs(ReviewStatus.HIDDEN, false);

		ReviewDetailResponse response = service.build(REVIEW_ID, AUTHOR);

		assertThat(response.status()).isEqualTo(ReviewStatus.HIDDEN);
		assertThat(response.mine()).isTrue();

		when(reviewMapper.findDetailById(REVIEW_ID)).thenReturn(null);
		assertThatThrownBy(() -> service.build(REVIEW_ID, AUTHOR))
			.isInstanceOf(BusinessException.class)
			.extracting(e -> ((BusinessException) e).getErrorCode())
			.isEqualTo((ErrorCode) GlobalErrorCode.INTERNAL_SERVER_ERROR);
	}
}
