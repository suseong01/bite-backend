package com.suseong01.bite.domain.review.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import com.suseong01.bite.domain.common.facade.CommonFacade;
import com.suseong01.bite.domain.common.facade.CommonStorageFacade;
import com.suseong01.bite.domain.review.dto.LocationVerifiedBy;
import com.suseong01.bite.domain.review.dto.ReviewAttachablePhotoRow;
import com.suseong01.bite.domain.review.dto.ReviewCreateRequest;
import com.suseong01.bite.domain.review.dto.ReviewCreateResponse;
import com.suseong01.bite.domain.review.dto.ReviewCreatedRow;
import com.suseong01.bite.domain.review.dto.ReviewInsertRow;
import com.suseong01.bite.domain.review.dto.ReviewLocation;
import com.suseong01.bite.domain.review.dto.ReviewPhotoRow;
import com.suseong01.bite.domain.review.exception.ReviewErrorCode;
import com.suseong01.bite.domain.review.mapper.ReviewMapper;
import com.suseong01.bite.domain.review.mapper.ReviewPhotoMapper;
import com.suseong01.bite.domain.store.dto.StoreLocation;
import com.suseong01.bite.domain.store.dto.StoreStatus;
import com.suseong01.bite.domain.store.facade.StoreFacade;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.ErrorCode;
import com.suseong01.bite.global.exception.GlobalErrorCode;
import com.suseong01.bite.global.security.MemberSanctionChecker;

/**
 * 리뷰 작성 서비스. 검증 순서, 위치·사진 판정, 저장 실패 시 에러 코드, 응답 조립. FUNC-REVIEW-001
 * 매퍼·facade 는 mock 이고 저장 로직(ReviewCreateWriter)은 실제 객체를 쓴다. 트랜잭션 롤백·동시성은 DB 통합 테스트가 맡는다.
 */
class ReviewCreateServiceTest {

	private static final long MEMBER_ID = 7L;
	private static final long STORE_ID = 1024L;
	private static final long REVIEW_ID = 880L;
	private static final int BASE_CATEGORY_ID = 3;
	private static final int SPECIALTY_ID = 21;
	private static final double STORE_LAT = 37.0;
	private static final double STORE_LNG = 127.0;

	private MemberSanctionChecker sanctionChecker;
	private StoreFacade storeFacade;
	private CommonFacade commonFacade;
	private CommonStorageFacade storageFacade;
	private ReviewMapper reviewMapper;
	private ReviewPhotoMapper photoMapper;
	private ReviewCreateService service;

	@BeforeEach
	void setUp() {
		sanctionChecker = mock(MemberSanctionChecker.class);
		storeFacade = mock(StoreFacade.class);
		commonFacade = mock(CommonFacade.class);
		storageFacade = mock(CommonStorageFacade.class);
		reviewMapper = mock(ReviewMapper.class);
		photoMapper = mock(ReviewPhotoMapper.class);

		when(storageFacade.toUrl(any())).thenAnswer(inv -> "https://cdn.bite.example/" + inv.getArgument(0));
		when(commonFacade.isSpecialtyOf(SPECIALTY_ID, BASE_CATEGORY_ID)).thenReturn(true);
		storeIs(StoreStatus.OPEN, STORE_LAT, STORE_LNG);
		// INSERT 후 생성 id 가 row 에 채워지는 것을 흉내낸다
		doAnswer(inv -> {
			setId(inv.getArgument(0), REVIEW_ID);
			return null;
		}).when(reviewMapper).insertReview(any());
		stubCreatedRow(null);

		service = new ReviewCreateService(sanctionChecker, new ReviewCreateValidator(), storeFacade, commonFacade,
			storageFacade, new LocationVerificationService(new ReviewPhotoProperties(500)),
			new ReviewCreateWriter(reviewMapper, photoMapper, mock(StoreScoreRefresher.class)), reviewMapper, photoMapper);
	}

	private void storeIs(StoreStatus status, Double lat, Double lng) {
		when(storeFacade.findLocation(STORE_ID)).thenReturn(Optional.of(StoreLocation.builder()
			.status(status).categoryId(BASE_CATEGORY_ID).lat(lat).lng(lng).build()));
	}

	private void stubCreatedRow(String profileImageKey) {
		when(reviewMapper.findCreatedById(REVIEW_ID)).thenReturn(ReviewCreatedRow.builder()
			.reviewId(REVIEW_ID).rating(new BigDecimal("4.3")).content("국물이 진하다")
			.specialtyCategoryId(SPECIALTY_ID).locationVerifiedBy(LocationVerifiedBy.GPS)
			.createdAt(LocalDateTime.of(2026, 12, 10, 14, 20))
			.memberId(MEMBER_ID).nickname("라멘러버").profileImageKey(profileImageKey)
			.storeId(STORE_ID).storeName("멘야하나비 홍대점").build());
		when(reviewMapper.findMenuNames(REVIEW_ID)).thenReturn(List.of("시오라멘", "교자"));
		when(reviewMapper.findExpertCategoryNames(MEMBER_ID)).thenReturn(List.of("일식"));
		when(photoMapper.findByReviewId(REVIEW_ID)).thenReturn(List.of(
			ReviewPhotoRow.builder().id(7001L).imageKey("reviews/a.jpg").sortOrder(1).build(),
			ReviewPhotoRow.builder().id(7002L).imageKey("reviews/b.png").sortOrder(2).build()));
	}

	private static void setId(ReviewInsertRow row, long id) {
		try {
			var field = ReviewInsertRow.class.getDeclaredField("id");
			field.setAccessible(true);
			field.set(row, id);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	private ReviewLocation nearStore() {
		return new ReviewLocation(STORE_LAT, STORE_LNG);
	}

	/** 가게에서 약 1.1km 떨어진 위치(반경 500m 밖) */
	private ReviewLocation farFromStore() {
		return new ReviewLocation(STORE_LAT + 0.01, STORE_LNG);
	}

	private ReviewCreateRequest request(Integer specialtyId, List<Long> photoIds, ReviewLocation location) {
		return new ReviewCreateRequest(new BigDecimal("4.3"), " 국물이 진하다 ", List.of(" 시오라멘", "교자", "시오라멘"),
			specialtyId, photoIds, location);
	}

	private ReviewCreateResponse create(ReviewCreateRequest request) {
		return service.create(MEMBER_ID, STORE_ID, request);
	}

	private void assertError(Runnable action, ErrorCode expected) {
		assertThatThrownBy(action::run).isInstanceOfSatisfying(BusinessException.class,
			e -> assertThat(e.getErrorCode()).isEqualTo(expected));
	}

	private void photosAttachable(boolean firstGeo, boolean secondGeo) {
		when(photoMapper.findAttachable(MEMBER_ID, STORE_ID, List.of(7001L, 7002L))).thenReturn(List.of(
			ReviewAttachablePhotoRow.builder().id(7001L).geoVerified(firstGeo).build(),
			ReviewAttachablePhotoRow.builder().id(7002L).geoVerified(secondGeo).build()));
		when(photoMapper.attachToReview(REVIEW_ID, MEMBER_ID, STORE_ID, List.of(7001L, 7002L))).thenReturn(2);
	}

	private void assertNothingSaved() {
		verify(reviewMapper, never()).insertReview(any());
		verify(reviewMapper, never()).insertMenus(anyLong(), anyList());
		verify(photoMapper, never()).attachToReview(anyLong(), anyLong(), anyLong(), anyList());
	}

	@Test
	@DisplayName("정상 요청: 정리한 값으로 review·메뉴를 저장하고 사진을 순서대로 연결하며 응답을 만든다 (AC-001-01)")
	void success() {
		photosAttachable(false, false);

		ReviewCreateResponse response = create(request(SPECIALTY_ID, List.of(7001L, 7002L), nearStore()));

		ArgumentCaptor<ReviewInsertRow> row = ArgumentCaptor.forClass(ReviewInsertRow.class);
		verify(reviewMapper).insertReview(row.capture());
		assertThat(row.getValue().getMemberId()).isEqualTo(MEMBER_ID);
		assertThat(row.getValue().getStoreId()).isEqualTo(STORE_ID);
		assertThat(row.getValue().getContent()).isEqualTo("국물이 진하다");
		assertThat(row.getValue().getRating()).isEqualByComparingTo("4.3");
		assertThat(row.getValue().getSpecialtyCategoryId()).isEqualTo(SPECIALTY_ID);
		assertThat(row.getValue().getLocationVerifiedBy()).isEqualTo(LocationVerifiedBy.GPS);
		verify(reviewMapper).insertMenus(REVIEW_ID, List.of("시오라멘", "교자"));
		verify(photoMapper).attachToReview(REVIEW_ID, MEMBER_ID, STORE_ID, List.of(7001L, 7002L));

		assertThat(response.reviewId()).isEqualTo(REVIEW_ID);
		assertThat(response.menus()).containsExactly("시오라멘", "교자");
		assertThat(response.photos()).extracting(ReviewCreateResponse.Photo::sortOrder).containsExactly(1, 2);
		assertThat(response.photos().get(0).url()).isEqualTo("https://cdn.bite.example/reviews/a.jpg");
		assertThat(response.createdAt().toString()).isEqualTo("2026-12-10T14:20+09:00");
		assertThat(response.reviewer().expertCategories()).containsExactly("일식");
		assertThat(response.reviewer().profileImageUrl()).isNull();
		assertThat(response.store().name()).isEqualTo("멘야하나비 홍대점");
		assertThat(response.locationVerifiedBy()).isEqualTo(LocationVerifiedBy.GPS);
	}

	@Test
	@DisplayName("프로필 사진 키가 있으면 URL 로 바꿔 내려준다")
	void profileImageUrl() {
		stubCreatedRow("profiles/7/a9b8.jpg");

		ReviewCreateResponse response = create(request(null, List.of(), nearStore()));

		assertThat(response.reviewer().profileImageUrl()).isEqualTo("https://cdn.bite.example/profiles/7/a9b8.jpg");
	}

	@Test
	@DisplayName("메뉴·사진이 없으면 메뉴 INSERT 와 사진 조회·연결을 하지 않는다")
	void withoutMenusAndPhotos() {
		ReviewCreateRequest request = new ReviewCreateRequest(new BigDecimal("4.0"), "맛있다", null, null, null,
			nearStore());

		create(request);

		verify(reviewMapper).insertReview(any());
		verify(reviewMapper, never()).insertMenus(anyLong(), anyList());
		verify(photoMapper, never()).findAttachable(anyLong(), anyLong(), anyList());
		verify(photoMapper, never()).attachToReview(anyLong(), anyLong(), anyLong(), anyList());
	}

	@Test
	@DisplayName("제재 중인 회원은 입력을 보기 전에 MEMBER_SANCTIONED (AC-001-06)")
	void sanctioned() {
		when(sanctionChecker.isSanctioned(MEMBER_ID)).thenReturn(true);

		// 입력도 잘못됐지만 제재가 먼저다
		assertError(() -> create(new ReviewCreateRequest(null, null, null, null, null, null)),
			GlobalErrorCode.MEMBER_SANCTIONED);
		assertNothingSaved();
	}

	@Test
	@DisplayName("입력이 잘못되면 INVALID_INPUT 이고 가게를 조회하지 않는다 (AC-001-05)")
	void invalidInput() {
		ReviewCreateRequest badRating = new ReviewCreateRequest(new BigDecimal("4.35"), "맛있다", null, null, null,
			nearStore());

		assertError(() -> create(badRating), GlobalErrorCode.INVALID_INPUT);
		verify(storeFacade, never()).findLocation(anyLong());
		assertNothingSaved();
	}

	@Test
	@DisplayName("없는 가게는 STORE_NOT_FOUND")
	void storeNotFound() {
		when(storeFacade.findLocation(STORE_ID)).thenReturn(Optional.empty());

		assertError(() -> create(request(null, List.of(), nearStore())), ReviewErrorCode.STORE_NOT_FOUND);
		assertNothingSaved();
	}

	@Test
	@DisplayName("폐업 가게는 STORE_CLOSED (AC-001-06)")
	void storeClosed() {
		storeIs(StoreStatus.CLOSED, STORE_LAT, STORE_LNG);

		assertError(() -> create(request(null, List.of(), nearStore())), ReviewErrorCode.STORE_CLOSED);
		assertNothingSaved();
	}

	@Test
	@DisplayName("휴업 가게는 영업 중과 같게 리뷰를 쓸 수 있다")
	void suspendedStoreAllowed() {
		storeIs(StoreStatus.SUSPENDED, STORE_LAT, STORE_LNG);

		assertThat(create(request(null, List.of(), nearStore())).reviewId()).isEqualTo(REVIEW_ID);
	}

	@Test
	@DisplayName("이 가게의 기본 카테고리 아래가 아닌 특화 카테고리는 INVALID_INPUT")
	void wrongSpecialtyCategory() {
		when(commonFacade.isSpecialtyOf(99, BASE_CATEGORY_ID)).thenReturn(false);

		assertError(() -> create(request(99, List.of(), nearStore())), GlobalErrorCode.INVALID_INPUT);
		assertNothingSaved();
	}

	@Test
	@DisplayName("특화 카테고리를 안 골랐으면 카테고리 검증을 하지 않는다")
	void noSpecialtyCategory() {
		create(request(null, List.of(), nearStore()));

		verify(commonFacade, never()).isSpecialtyOf(any(), any());
	}

	@Test
	@DisplayName("남의 사진·다른 가게 사진·연결된 사진이 섞이면 PHOTO_NOT_FOUND 이고 저장하지 않는다 (AC-001-04)")
	void photoNotAttachable() {
		when(photoMapper.findAttachable(MEMBER_ID, STORE_ID, List.of(7001L, 7002L)))
			.thenReturn(List.of(ReviewAttachablePhotoRow.builder().id(7001L).geoVerified(true).build()));

		assertError(() -> create(request(null, List.of(7001L, 7002L), nearStore())), ReviewErrorCode.PHOTO_NOT_FOUND);
		assertNothingSaved();
	}

	@Test
	@DisplayName("저장 중 연결된 사진 수가 모자라면(다른 요청이 먼저 연결) PHOTO_NOT_FOUND")
	void photoRaceOnAttach() {
		photosAttachable(true, true);
		when(photoMapper.attachToReview(REVIEW_ID, MEMBER_ID, STORE_ID, List.of(7001L, 7002L))).thenReturn(1);

		assertError(() -> create(request(null, List.of(7001L, 7002L), nearStore())), ReviewErrorCode.PHOTO_NOT_FOUND);
	}

	@Test
	@DisplayName("현재 위치도 사진도 반경 밖이면 LOCATION_NOT_VERIFIED 이고 아무것도 저장하지 않는다 (AC-001-03)")
	void locationNotVerified() {
		photosAttachable(false, false);

		assertError(() -> create(request(null, List.of(7001L, 7002L), farFromStore())),
			ReviewErrorCode.LOCATION_NOT_VERIFIED);
		assertNothingSaved();
	}

	@Test
	@DisplayName("위치를 안 보내도 촬영 위치가 반경 안인 사진이 있으면 PHOTO 로 통과한다")
	void verifiedByPhoto() {
		photosAttachable(false, true);

		create(request(null, List.of(7001L, 7002L), null));

		ArgumentCaptor<ReviewInsertRow> row = ArgumentCaptor.forClass(ReviewInsertRow.class);
		verify(reviewMapper).insertReview(row.capture());
		assertThat(row.getValue().getLocationVerifiedBy()).isEqualTo(LocationVerifiedBy.PHOTO);
	}

	@Test
	@DisplayName("좌표 없는 가게는 위치를 안 보내도 EXEMPT 로 통과한다")
	void exemptStore() {
		storeIs(StoreStatus.OPEN, null, null);

		create(request(null, List.of(), null));

		ArgumentCaptor<ReviewInsertRow> row = ArgumentCaptor.forClass(ReviewInsertRow.class);
		verify(reviewMapper).insertReview(row.capture());
		assertThat(row.getValue().getLocationVerifiedBy()).isEqualTo(LocationVerifiedBy.EXEMPT);
	}

	@Test
	@DisplayName("이미 쓴 가게면(UNIQUE 위반) REVIEW_ALREADY_EXISTS 이고 메뉴·사진은 건드리지 않는다 (AC-001-02)")
	void alreadyExists() {
		photosAttachable(true, true);
		doThrow(new DuplicateKeyException("uk_review_member_store")).when(reviewMapper).insertReview(any());

		assertError(() -> create(request(null, List.of(7001L, 7002L), nearStore())),
			ReviewErrorCode.REVIEW_ALREADY_EXISTS);
		verify(reviewMapper, never()).insertMenus(anyLong(), anyList());
		verify(photoMapper, never()).attachToReview(anyLong(), anyLong(), anyLong(), anyList());
	}
}
