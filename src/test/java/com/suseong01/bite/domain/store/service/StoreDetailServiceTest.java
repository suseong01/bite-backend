package com.suseong01.bite.domain.store.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataAccessResourceFailureException;

import com.suseong01.bite.domain.common.facade.CommonFacade;
import com.suseong01.bite.domain.common.facade.CommonStorageFacade;
import com.suseong01.bite.domain.store.dto.StoreBadgesResponse;
import com.suseong01.bite.domain.store.dto.StoreDetailResponse;
import com.suseong01.bite.domain.store.dto.StoreDetailRow;
import com.suseong01.bite.domain.store.dto.StoreImageSource;
import com.suseong01.bite.domain.store.dto.StoreKakaoMatchStatus;
import com.suseong01.bite.domain.store.dto.StoreMyRow;
import com.suseong01.bite.domain.store.dto.StorePhotoCondition;
import com.suseong01.bite.domain.store.dto.StorePhotoRow;
import com.suseong01.bite.domain.store.dto.StoreStatus;
import com.suseong01.bite.domain.store.exception.StoreErrorCode;
import com.suseong01.bite.domain.store.mapper.StoreDetailMapper;
import com.suseong01.bite.domain.store.mapper.StorePhotoMapper;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalErrorCode;

/**
 * 가게 상세 서비스: 응답 조립, my, 최근 본 가게 기록, 에러. FUNC-STORE-008, AC-STORE-008-01~05
 */
class StoreDetailServiceTest {

	private static final long STORE_ID = 1024L;
	private static final long MEMBER_ID = 7L;

	private StoreDetailMapper detailMapper;
	private StorePhotoMapper photoMapper;
	private StoreBadgeService badgeService;
	private StoreRecentViewWriter recentViewWriter;
	private CommonStorageFacade storageFacade;
	private StoreKakaoMatchService kakaoMatchService;
	private StoreImageService imageService;
	private StoreDetailService service;

	@BeforeEach
	void setUp() {
		detailMapper = mock(StoreDetailMapper.class);
		photoMapper = mock(StorePhotoMapper.class);
		badgeService = mock(StoreBadgeService.class);
		recentViewWriter = mock(StoreRecentViewWriter.class);
		storageFacade = mock(CommonStorageFacade.class);
		kakaoMatchService = mock(StoreKakaoMatchService.class);
		imageService = mock(StoreImageService.class);
		CommonFacade commonFacade = mock(CommonFacade.class);
		when(commonFacade.findAreaName("서울 마포구 서교동 000", "서울 마포구 와우산로 00")).thenReturn("홍대");
		service = new StoreDetailService(detailMapper, photoMapper, badgeService, recentViewWriter, storageFacade,
			commonFacade, kakaoMatchService, imageService);

		when(photoMapper.findPhotos(any())).thenReturn(List.of());
		when(badgeService.findBadges(anyList())).thenReturn(Map.of(STORE_ID, noBadges()));
		when(storageFacade.toUrl(any())).thenAnswer(inv -> "https://cdn.bite.example/" + inv.getArgument(0));
	}

	private StoreBadgesResponse noBadges() {
		return new StoreBadgesResponse(null, List.of(), List.of());
	}

	private StoreDetailRow.StoreDetailRowBuilder openStore() {
		return StoreDetailRow.builder().storeId(STORE_ID).name("멘야하나비 홍대점").categoryName("일식")
			.specialtyName("라멘").regionName("마포구").roadAddress("서울 마포구 와우산로 00")
			.jibunAddress("서울 마포구 서교동 000").phone("02-000-0000")
			.kakaoPlaceUrl("https://place.map.kakao.com/00000000").status(StoreStatus.OPEN)
			.lat(new BigDecimal("37.5563120")).lng(new BigDecimal("126.9236410"))
			.weightedScore(new BigDecimal("4.312")).reviewCount(57).reviewerCount(55)
			.calculatedAt(LocalDateTime.of(2026, 12, 10, 4, 12, 0));
	}

	private void storeIs(StoreDetailRow row) {
		when(detailMapper.findDetail(STORE_ID)).thenReturn(row);
	}

	private StorePhotoRow photo(long photoId, long reviewId) {
		return StorePhotoRow.builder().photoId(photoId).imageKey("reviews/" + reviewId + "/1.webp")
			.reviewId(reviewId).sortOrder(1).createdAt(LocalDateTime.of(2026, 12, 6, 16, 10, 2)).build();
	}

	// ---------- 응답 조립 ----------

	@Test
	@DisplayName("기본 정보·평점 요약·사진·배지가 한 번에 조립되고 시각은 +09:00 이다 (AC-008-01)")
	void buildsResponse() {
		storeIs(openStore().build());
		when(photoMapper.findPhotos(any())).thenReturn(List.of(photo(301L, 880L), photo(302L, 870L)));
		StoreBadgesResponse badges = new StoreBadgesResponse(new StoreBadgesResponse.Ranking("마포구", "일식", 2),
			List.of(), List.of());
		when(badgeService.findBadges(List.of(STORE_ID))).thenReturn(Map.of(STORE_ID, badges));

		StoreDetailResponse response = service.get(null, STORE_ID);

		assertThat(response.storeId()).isEqualTo(STORE_ID);
		assertThat(response.name()).isEqualTo("멘야하나비 홍대점");
		assertThat(response.categoryName()).isEqualTo("일식");
		assertThat(response.specialtyName()).isEqualTo("라멘");
		assertThat(response.regionName()).isEqualTo("마포구");
		assertThat(response.areaName()).isEqualTo("홍대");
		assertThat(response.roadAddress()).isEqualTo("서울 마포구 와우산로 00");
		assertThat(response.jibunAddress()).isEqualTo("서울 마포구 서교동 000");
		assertThat(response.phone()).isEqualTo("02-000-0000");
		assertThat(response.kakaoPlaceUrl()).isEqualTo("https://place.map.kakao.com/00000000");
		assertThat(response.status()).isEqualTo(StoreStatus.OPEN);
		assertThat(response.closedAt()).isNull();
		assertThat(response.lat()).isEqualByComparingTo("37.5563120");
		assertThat(response.lng()).isEqualByComparingTo("126.9236410");
		assertThat(response.photos()).containsExactly(
			new StoreDetailResponse.Photo(301L, "https://cdn.bite.example/reviews/880/1.webp", 880L),
			new StoreDetailResponse.Photo(302L, "https://cdn.bite.example/reviews/870/1.webp", 870L));
		assertThat(response.score().weightedScore()).isEqualByComparingTo("4.312");
		assertThat(response.score().reviewCount()).isEqualTo(57);
		assertThat(response.score().reviewerCount()).isEqualTo(55);
		assertThat(response.score().calculatedAt().toString()).isEqualTo("2026-12-10T04:12+09:00");
		assertThat(response.badges()).isSameAs(badges);
	}

	@Test
	@DisplayName("대표 사진은 첫 페이지에서 10장만 조회한다")
	void photoLimitIsTen() {
		storeIs(openStore().build());

		service.get(null, STORE_ID);

		ArgumentCaptor<StorePhotoCondition> captor = ArgumentCaptor.forClass(StorePhotoCondition.class);
		verify(photoMapper).findPhotos(captor.capture());
		assertThat(captor.getValue()).isEqualTo(new StorePhotoCondition(STORE_ID, 0, 10));
	}

	@Test
	@DisplayName("사진이 없으면 photos 는 빈 목록이다")
	void noPhotos() {
		storeIs(openStore().build());

		assertThat(service.get(null, STORE_ID).photos()).isEmpty();
	}

	@Test
	@DisplayName("리뷰가 없는 가게는 평점 null, 리뷰·리뷰어 수 0, 계산 시각 null 이다 (AC-008-04)")
	void storeWithoutReviews() {
		storeIs(openStore().weightedScore(null).reviewCount(0).reviewerCount(0).calculatedAt(null).build());

		StoreDetailResponse.Score score = service.get(null, STORE_ID).score();

		assertThat(score.weightedScore()).isNull();
		assertThat(score.reviewCount()).isZero();
		assertThat(score.reviewerCount()).isZero();
		assertThat(score.calculatedAt()).isNull();
	}

	@Test
	@DisplayName("폐업 가게도 정상 응답이고 status=CLOSED, closedAt 이 온다 (AC-008-03)")
	void closedStore() {
		storeIs(openStore().status(StoreStatus.CLOSED).closedAt(LocalDate.of(2026, 11, 30)).build());

		StoreDetailResponse response = service.get(null, STORE_ID);

		assertThat(response.status()).isEqualTo(StoreStatus.CLOSED);
		assertThat(response.closedAt()).isEqualTo(LocalDate.of(2026, 11, 30));
	}

	@Test
	@DisplayName("휴업 가게는 status=SUSPENDED 이고 closedAt 은 null 이다")
	void suspendedStore() {
		storeIs(openStore().status(StoreStatus.SUSPENDED).build());

		StoreDetailResponse response = service.get(null, STORE_ID);

		assertThat(response.status()).isEqualTo(StoreStatus.SUSPENDED);
		assertThat(response.closedAt()).isNull();
	}

	@Test
	@DisplayName("좌표·카카오 링크·전화가 없으면 null 로 내려간다")
	void optionalFieldsAreNull() {
		storeIs(openStore().lat(null).lng(null).kakaoPlaceUrl(null).phone(null).specialtyName(null).build());

		StoreDetailResponse response = service.get(null, STORE_ID);

		assertThat(response.lat()).isNull();
		assertThat(response.lng()).isNull();
		assertThat(response.kakaoPlaceUrl()).isNull();
		assertThat(response.phone()).isNull();
		assertThat(response.specialtyName()).isNull();
	}

	// ---------- 대표사진 ----------

	@Test
	@DisplayName("리뷰 사진이 있으면 첫 장이 대표사진이고 TourAPI 는 보지 않는다")
	void reviewPhotoComesFirst() {
		storeIs(openStore().imageUrl("https://img.test/tour.jpg").build());
		when(photoMapper.findPhotos(any())).thenReturn(List.of(photo(301L, 880L), photo(302L, 870L)));

		StoreDetailResponse response = service.get(null, STORE_ID);

		assertThat(response.imageUrl()).isEqualTo("https://cdn.bite.example/reviews/880/1.webp");
		assertThat(response.imageSource()).isEqualTo(StoreImageSource.REVIEW);
		verify(imageService, never()).find(any());
	}

	@Test
	@DisplayName("리뷰 사진이 없으면 TourAPI 사진을 쓰고 photos 는 비어 있다")
	void tourImageWhenNoReviewPhoto() {
		StoreDetailRow row = openStore().build();
		storeIs(row);
		when(imageService.find(row)).thenReturn("https://img.test/tour.jpg");

		StoreDetailResponse response = service.get(null, STORE_ID);

		assertThat(response.imageUrl()).isEqualTo("https://img.test/tour.jpg");
		assertThat(response.imageSource()).isEqualTo(StoreImageSource.TOUR_API);
		assertThat(response.photos()).isEmpty();
	}

	@Test
	@DisplayName("둘 다 없으면 imageUrl 과 imageSource 는 null 이다")
	void noImage() {
		storeIs(openStore().build());

		StoreDetailResponse response = service.get(null, STORE_ID);

		assertThat(response.imageUrl()).isNull();
		assertThat(response.imageSource()).isNull();
	}

	// ---------- 카카오 매칭 ----------

	@Test
	@DisplayName("PENDING 가게는 매칭을 시도하고 그 링크를 내려준다 (AC-012-01)")
	void pendingStoreIsMatched() {
		StoreDetailRow row = openStore().kakaoPlaceUrl(null).kakaoMatchStatus(StoreKakaoMatchStatus.PENDING).build();
		storeIs(row);
		when(kakaoMatchService.match(row)).thenReturn("https://place.map.kakao.com/1");

		assertThat(service.get(null, STORE_ID).kakaoPlaceUrl()).isEqualTo("https://place.map.kakao.com/1");
	}

	@Test
	@DisplayName("MATCHED·NONE 가게는 매칭하지 않는다")
	void finishedStoreIsNotMatched() {
		storeIs(openStore().kakaoMatchStatus(StoreKakaoMatchStatus.MATCHED).build());
		service.get(null, STORE_ID);
		storeIs(openStore().kakaoPlaceUrl(null).kakaoMatchStatus(StoreKakaoMatchStatus.NONE).build());
		service.get(null, STORE_ID);

		verify(kakaoMatchService, never()).match(any());
	}

	// ---------- my ----------

	@Test
	@DisplayName("비회원은 my=null 이고 my 조회도 최근 본 가게 기록도 하지 않는다")
	void anonymousHasNoMy() {
		storeIs(openStore().build());

		StoreDetailResponse response = service.get(null, STORE_ID);

		assertThat(response.my()).isNull();
		verify(detailMapper, never()).findMy(any(), any());
		verify(recentViewWriter, never()).record(any(), any());
	}

	@Test
	@DisplayName("로그인 회원은 찜·리뷰가 있으면 wished·reviewed 와 ID 가 채워진다")
	void memberWithWishAndReview() {
		storeIs(openStore().build());
		when(detailMapper.findMy(MEMBER_ID, STORE_ID))
			.thenReturn(StoreMyRow.builder().wishId(55L).reviewId(880L).build());

		StoreDetailResponse.My my = service.get(MEMBER_ID, STORE_ID).my();

		assertThat(my).isEqualTo(new StoreDetailResponse.My(true, 55L, true, 880L));
	}

	@Test
	@DisplayName("로그인 회원이어도 찜·리뷰가 없으면 false 와 null ID 이다(my 자체는 null 이 아니다)")
	void memberWithoutWishAndReview() {
		storeIs(openStore().build());
		// 실제 매퍼는 두 값이 모두 NULL 이면 객체 없이 null 을 돌려준다
		when(detailMapper.findMy(MEMBER_ID, STORE_ID)).thenReturn(null);

		StoreDetailResponse.My my = service.get(MEMBER_ID, STORE_ID).my();

		assertThat(my).isEqualTo(new StoreDetailResponse.My(false, null, false, null));
	}

	@Test
	@DisplayName("my 행의 두 ID 가 모두 null 인 객체가 와도 같은 결과다")
	void memberWithEmptyMyRow() {
		storeIs(openStore().build());
		when(detailMapper.findMy(MEMBER_ID, STORE_ID)).thenReturn(StoreMyRow.builder().build());

		assertThat(service.get(MEMBER_ID, STORE_ID).my())
			.isEqualTo(new StoreDetailResponse.My(false, null, false, null));
	}

	@Test
	@DisplayName("찜만 있거나 리뷰만 있는 경우도 각각 반영된다")
	void memberWithOnlyOne() {
		storeIs(openStore().build());
		when(detailMapper.findMy(MEMBER_ID, STORE_ID)).thenReturn(StoreMyRow.builder().wishId(55L).build());
		assertThat(service.get(MEMBER_ID, STORE_ID).my()).isEqualTo(new StoreDetailResponse.My(true, 55L, false, null));

		when(detailMapper.findMy(MEMBER_ID, STORE_ID)).thenReturn(StoreMyRow.builder().reviewId(880L).build());
		assertThat(service.get(MEMBER_ID, STORE_ID).my())
			.isEqualTo(new StoreDetailResponse.My(false, null, true, 880L));
	}

	// ---------- 최근 본 가게 ----------

	@Test
	@DisplayName("로그인 회원이 보면 최근 본 가게에 기록한다 (AC-008-05)")
	void recordsRecentViewForMember() {
		storeIs(openStore().build());
		when(detailMapper.findMy(anyLong(), anyLong())).thenReturn(StoreMyRow.builder().build());

		service.get(MEMBER_ID, STORE_ID);

		verify(recentViewWriter).record(MEMBER_ID, STORE_ID);
	}

	@Test
	@DisplayName("폐업 가게를 봐도 최근 본 가게에 기록한다")
	void recordsRecentViewForClosedStore() {
		storeIs(openStore().status(StoreStatus.CLOSED).closedAt(LocalDate.of(2026, 11, 30)).build());
		when(detailMapper.findMy(anyLong(), anyLong())).thenReturn(StoreMyRow.builder().build());

		service.get(MEMBER_ID, STORE_ID);

		verify(recentViewWriter).record(MEMBER_ID, STORE_ID);
	}

	@Test
	@DisplayName("기록에 실패해도 상세 응답은 그대로 성공한다")
	void recentViewFailureDoesNotBreakResponse() {
		storeIs(openStore().build());
		when(detailMapper.findMy(anyLong(), anyLong())).thenReturn(StoreMyRow.builder().wishId(55L).build());
		doThrow(new DataAccessResourceFailureException("db down")).when(recentViewWriter).record(MEMBER_ID, STORE_ID);

		StoreDetailResponse response = service.get(MEMBER_ID, STORE_ID);

		assertThat(response.storeId()).isEqualTo(STORE_ID);
		assertThat(response.my().wished()).isTrue();
	}

	// ---------- 에러 ----------

	@Test
	@DisplayName("없는 가게는 STORE_NOT_FOUND 이고 사진·배지·my 를 조회하거나 기록하지 않는다 (AC-008-02)")
	void storeNotFound() {
		when(detailMapper.findDetail(STORE_ID)).thenReturn(null);

		assertThatThrownBy(() -> service.get(MEMBER_ID, STORE_ID)).isInstanceOfSatisfying(BusinessException.class,
			e -> assertThat(e.getErrorCode()).isEqualTo(StoreErrorCode.STORE_NOT_FOUND));
		verify(photoMapper, never()).findPhotos(any());
		verify(badgeService, never()).findBadges(anyList());
		verify(detailMapper, never()).findMy(any(), any());
		verify(recentViewWriter, never()).record(any(), any());
	}

	@Test
	@DisplayName("가게 ID 가 1 미만이면 DB 를 보지 않고 INVALID_INPUT")
	void invalidStoreId() {
		assertThatThrownBy(() -> service.get(null, 0L)).isInstanceOfSatisfying(BusinessException.class,
			e -> assertThat(e.getErrorCode()).isEqualTo(GlobalErrorCode.INVALID_INPUT));
		assertThatThrownBy(() -> service.get(null, null)).isInstanceOfSatisfying(BusinessException.class,
			e -> assertThat(e.getErrorCode()).isEqualTo(GlobalErrorCode.INVALID_INPUT));
		verify(detailMapper, never()).findDetail(any());
	}
}
