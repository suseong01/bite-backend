package com.suseong01.bite.domain.review.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import com.suseong01.bite.domain.common.facade.CommonFacade;
import com.suseong01.bite.domain.common.facade.CommonStorageFacade;
import com.suseong01.bite.domain.review.dto.ReviewDetailResponse;
import com.suseong01.bite.domain.review.dto.ReviewOwnerRow;
import com.suseong01.bite.domain.review.dto.ReviewStatus;
import com.suseong01.bite.domain.review.dto.ReviewUpdateInput;
import com.suseong01.bite.domain.review.dto.ReviewUpdateRequest;
import com.suseong01.bite.domain.review.exception.ReviewErrorCode;
import com.suseong01.bite.domain.review.mapper.ReviewPhotoMapper;
import com.suseong01.bite.domain.store.dto.StoreLocation;
import com.suseong01.bite.domain.store.dto.StoreStatus;
import com.suseong01.bite.domain.store.facade.StoreFacade;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.ErrorCode;
import com.suseong01.bite.global.exception.GlobalErrorCode;
import com.suseong01.bite.global.security.MemberSanctionChecker;

/**
 * 리뷰 수정 서비스. 단계 순서(제재 → 검증 → 본인 확인 → 카테고리 → 사진 → 저장 → S3 삭제 → 응답), 실패 시 저장 안 함. FUNC-REVIEW-003
 * 검증기는 실제 객체이고 나머지 협력 객체는 mock 이다. 가드 분기는 ReviewOwnerGuardTest, SQL 은 ReviewMapperTest 가 맡는다.
 */
class ReviewUpdateServiceTest {

	private static final long REVIEW_ID = 880L;
	private static final long ME = 7L;
	private static final long STORE_ID = 1024L;
	private static final int STORE_CATEGORY_ID = 3;

	private MemberSanctionChecker sanctionChecker;
	private ReviewOwnerGuard guard;
	private StoreFacade storeFacade;
	private CommonFacade commonFacade;
	private CommonStorageFacade storageFacade;
	private ReviewPhotoMapper photoMapper;
	private ReviewUpdateWriter writer;
	private ReviewDetailService detailService;
	private ReviewDetailResponse detailResponse;
	private ReviewUpdateService service;

	@BeforeEach
	void setUp() {
		sanctionChecker = mock(MemberSanctionChecker.class);
		guard = mock(ReviewOwnerGuard.class);
		storeFacade = mock(StoreFacade.class);
		commonFacade = mock(CommonFacade.class);
		storageFacade = mock(CommonStorageFacade.class);
		photoMapper = mock(ReviewPhotoMapper.class);
		writer = mock(ReviewUpdateWriter.class);
		detailService = mock(ReviewDetailService.class);
		detailResponse = mock(ReviewDetailResponse.class);

		when(guard.requireOwned(ME, REVIEW_ID)).thenReturn(ReviewOwnerRow.builder()
			.reviewId(REVIEW_ID).memberId(ME).storeId(STORE_ID).status(ReviewStatus.VISIBLE).build());
		when(storeFacade.findLocation(STORE_ID)).thenReturn(Optional.of(
			StoreLocation.builder().status(StoreStatus.OPEN).categoryId(STORE_CATEGORY_ID).build()));
		when(commonFacade.isSpecialtyOf(21, STORE_CATEGORY_ID)).thenReturn(true);
		when(writer.write(anyLong(), anyLong(), anyLong(), any())).thenReturn(List.of());
		when(detailService.build(REVIEW_ID, ME)).thenReturn(detailResponse);

		service = new ReviewUpdateService(sanctionChecker, new ReviewUpdateValidator(new ReviewCreateValidator()),
			guard, storeFacade, commonFacade, storageFacade, photoMapper, writer, detailService);
	}

	private ReviewUpdateRequest request(Integer specialtyCategoryId, List<Long> photoIds) {
		return new ReviewUpdateRequest(new BigDecimal("4.5"), "두 번째 방문도 만족", List.of("시오라멘"),
			specialtyCategoryId, photoIds);
	}

	private void assertError(ReviewUpdateRequest request, ErrorCode expected) {
		assertThatThrownBy(() -> service.update(ME, REVIEW_ID, request))
			.isInstanceOf(BusinessException.class)
			.extracting(e -> ((BusinessException) e).getErrorCode())
			.isEqualTo(expected);
		verify(writer, never()).write(anyLong(), anyLong(), anyLong(), any());
	}

	@Test
	@DisplayName("정상 수정은 검증·확인 뒤 저장하고, 빠진 사진 S3 객체를 저장 후 지우고, 수정된 상세를 돌려준다 (AC-REVIEW-003-03)")
	void updates() {
		List<Long> photoIds = List.of(7002L, 7001L);
		when(photoMapper.findUpdatableIds(REVIEW_ID, ME, STORE_ID, photoIds)).thenReturn(List.of(7001L, 7002L));
		when(writer.write(eq(REVIEW_ID), eq(ME), eq(STORE_ID), any())).thenReturn(List.of("reviews/2026/12/gone.jpg"));

		ReviewDetailResponse response = service.update(ME, REVIEW_ID, request(21, photoIds));

		assertThat(response).isSameAs(detailResponse);
		InOrder order = inOrder(sanctionChecker, guard, photoMapper, writer, storageFacade, detailService);
		order.verify(sanctionChecker).isSanctioned(ME);
		order.verify(guard).requireOwned(ME, REVIEW_ID);
		order.verify(photoMapper).findUpdatableIds(REVIEW_ID, ME, STORE_ID, photoIds);
		order.verify(writer).write(eq(REVIEW_ID), eq(ME), eq(STORE_ID), any(ReviewUpdateInput.class));
		order.verify(storageFacade).deleteQuietly(List.of("reviews/2026/12/gone.jpg"));
		order.verify(detailService).build(REVIEW_ID, ME);
	}

	@Test
	@DisplayName("writer 에는 정리된 입력(사진 순서 포함)을 넘긴다")
	void passesNormalizedInput() {
		when(photoMapper.findUpdatableIds(anyLong(), anyLong(), anyLong(), anyList())).thenReturn(List.of(1L, 2L));

		service.update(ME, REVIEW_ID, new ReviewUpdateRequest(new BigDecimal("4.50"), "  본문  ",
			List.of(" 시오라멘 ", "시오라멘"), 21, List.of(2L, 1L)));

		org.mockito.ArgumentCaptor<ReviewUpdateInput> captor = org.mockito.ArgumentCaptor
			.forClass(ReviewUpdateInput.class);
		verify(writer).write(eq(REVIEW_ID), eq(ME), eq(STORE_ID), captor.capture());
		assertThat(captor.getValue().content()).isEqualTo("본문");
		assertThat(captor.getValue().menus()).containsExactly("시오라멘");
		assertThat(captor.getValue().photoIds()).containsExactly(2L, 1L);
		assertThat(captor.getValue().rating()).isEqualByComparingTo("4.5");
	}

	@Test
	@DisplayName("빠진 사진이 없으면 S3 삭제를 부르지 않는다")
	void noRemovedPhotos() {
		service.update(ME, REVIEW_ID, request(null, List.of()));

		verifyNoInteractions(storageFacade);
	}

	@Test
	@DisplayName("제재 중인 회원은 MEMBER_SANCTIONED 이고 아무것도 확인·저장하지 않는다")
	void sanctioned() {
		when(sanctionChecker.isSanctioned(ME)).thenReturn(true);

		assertError(request(21, List.of()), GlobalErrorCode.MEMBER_SANCTIONED);

		verifyNoInteractions(guard, photoMapper);
	}

	@Test
	@DisplayName("입력 형식이 틀리면 INVALID_INPUT 이고 본인 확인 전에 끝난다")
	void invalidInput() {
		assertError(new ReviewUpdateRequest(null, "본문", List.of(), null, List.of()), GlobalErrorCode.INVALID_INPUT);

		verifyNoInteractions(guard);
	}

	@Test
	@DisplayName("남의 공개 리뷰(FORBIDDEN)·남의 숨김 리뷰(REVIEW_NOT_FOUND)는 가드 예외가 그대로 나가고 저장하지 않는다 (AC-REVIEW-003-01)")
	void guardRejects() {
		doThrow(new BusinessException(GlobalErrorCode.FORBIDDEN)).when(guard).requireOwned(ME, REVIEW_ID);
		assertError(request(21, List.of()), GlobalErrorCode.FORBIDDEN);

		doThrow(new BusinessException(ReviewErrorCode.REVIEW_NOT_FOUND)).when(guard).requireOwned(ME, REVIEW_ID);
		assertError(request(21, List.of()), ReviewErrorCode.REVIEW_NOT_FOUND);

		verifyNoInteractions(photoMapper);
	}

	@Test
	@DisplayName("가게 기본 카테고리에 속하지 않는 특화 카테고리는 INVALID_INPUT 이다")
	void wrongSpecialtyCategory() {
		when(commonFacade.isSpecialtyOf(99, STORE_CATEGORY_ID)).thenReturn(false);

		assertError(request(99, List.of()), GlobalErrorCode.INVALID_INPUT);
	}

	@Test
	@DisplayName("특화 카테고리가 null 이면 가게를 조회하지 않고 통과한다. 폐업 가게의 내 리뷰도 고칠 수 있다")
	void nullSpecialtyAndClosedStore() {
		service.update(ME, REVIEW_ID, request(null, List.of()));
		verifyNoInteractions(storeFacade);

		when(storeFacade.findLocation(STORE_ID)).thenReturn(Optional.of(
			StoreLocation.builder().status(StoreStatus.CLOSED).categoryId(STORE_CATEGORY_ID).build()));
		service.update(ME, REVIEW_ID, request(21, List.of()));

		verify(writer, org.mockito.Mockito.times(2)).write(anyLong(), anyLong(), anyLong(), any());
	}

	@Test
	@DisplayName("남의 사진·다른 가게 사진·다른 리뷰 사진이 섞이면 PHOTO_NOT_FOUND 이고 저장하지 않는다")
	void foreignPhoto() {
		List<Long> photoIds = List.of(7002L, 7001L, 7105L);
		when(photoMapper.findUpdatableIds(REVIEW_ID, ME, STORE_ID, photoIds)).thenReturn(List.of(7001L, 7002L));

		assertError(request(21, photoIds), ReviewErrorCode.PHOTO_NOT_FOUND);

		verifyNoInteractions(storageFacade);
	}

	@Test
	@DisplayName("사진이 11장이면 PHOTO_LIMIT_EXCEEDED 이다")
	void tooManyPhotos() {
		List<Long> eleven = java.util.stream.LongStream.rangeClosed(1, 11).boxed().toList();

		assertError(request(21, eleven), ReviewErrorCode.PHOTO_LIMIT_EXCEEDED);
	}

	@Test
	@DisplayName("사진이 없으면 사진 소유 확인 DB 를 부르지 않는다")
	void noPhotosSkipsLookup() {
		service.update(ME, REVIEW_ID, request(null, List.of()));

		verify(photoMapper, never()).findUpdatableIds(anyLong(), anyLong(), anyLong(), anyList());
	}

	@Test
	@DisplayName("저장이 실패하면 S3 객체를 지우지 않고 응답도 만들지 않는다")
	void writerFails() {
		when(writer.write(anyLong(), anyLong(), anyLong(), any()))
			.thenThrow(new BusinessException(ReviewErrorCode.PHOTO_NOT_FOUND));

		assertThatThrownBy(() -> service.update(ME, REVIEW_ID, request(null, List.of())))
			.isInstanceOf(BusinessException.class);

		verifyNoInteractions(storageFacade);
		verify(detailService, never()).build(anyLong(), anyLong());
	}
}
