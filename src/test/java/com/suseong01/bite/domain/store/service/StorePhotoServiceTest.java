package com.suseong01.bite.domain.store.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.suseong01.bite.domain.common.facade.CommonStorageFacade;
import com.suseong01.bite.domain.store.dto.StoreLocation;
import com.suseong01.bite.domain.store.dto.StorePhotoCondition;
import com.suseong01.bite.domain.store.dto.StorePhotoResponse;
import com.suseong01.bite.domain.store.dto.StorePhotoRow;
import com.suseong01.bite.domain.store.dto.StoreStatus;
import com.suseong01.bite.domain.store.exception.StoreErrorCode;
import com.suseong01.bite.domain.store.mapper.StorePhotoMapper;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalErrorCode;
import com.suseong01.bite.global.response.PageResponse;

/**
 * 가게 사진 더보기 서비스: 가게 확인, URL·시각 조립, 페이지 응답. FUNC-STORE-017, AC-STORE-017-01·03·04
 */
class StorePhotoServiceTest {

	private static final long STORE_ID = 1024L;

	private StoreQueryService storeQueryService;
	private StorePhotoMapper mapper;
	private CommonStorageFacade storageFacade;
	private StorePhotoService service;

	@BeforeEach
	void setUp() {
		storeQueryService = mock(StoreQueryService.class);
		mapper = mock(StorePhotoMapper.class);
		storageFacade = mock(CommonStorageFacade.class);
		service = new StorePhotoService(storeQueryService, new StorePhotoValidator(), mapper, storageFacade);
	}

	private void storeExists(StoreStatus status) {
		when(storeQueryService.findLocation(STORE_ID))
			.thenReturn(Optional.of(StoreLocation.builder().status(status).build()));
	}

	private StorePhotoRow row(long photoId, long reviewId, int sortOrder) {
		return StorePhotoRow.builder().photoId(photoId).imageKey("reviews/" + reviewId + "/" + sortOrder + ".webp")
			.reviewId(reviewId).sortOrder(sortOrder).createdAt(LocalDateTime.of(2026, 12, 6, 16, 10, 2)).build();
	}

	@Test
	@DisplayName("사진마다 S3 키가 전체 URL 로, 작성 시각이 +09:00 으로 바뀌고 페이지 정보가 붙는다 (AC-017-01, 04)")
	void buildsPage() {
		storeExists(StoreStatus.OPEN);
		when(mapper.findPhotos(any())).thenReturn(List.of(row(301L, 880L, 1), row(302L, 880L, 2)));
		when(mapper.countPhotos(any())).thenReturn(84L);
		when(storageFacade.toUrl("reviews/880/1.webp")).thenReturn("https://cdn.bite.example/reviews/880/1.webp");
		when(storageFacade.toUrl("reviews/880/2.webp")).thenReturn("https://cdn.bite.example/reviews/880/2.webp");

		PageResponse<StorePhotoResponse> response = service.list(STORE_ID, null, null);

		assertThat(response.page()).isZero();
		assertThat(response.size()).isEqualTo(20);
		assertThat(response.totalCount()).isEqualTo(84);
		assertThat(response.hasNext()).isTrue();
		StorePhotoResponse first = response.items().get(0);
		assertThat(first.photoId()).isEqualTo(301L);
		assertThat(first.url()).isEqualTo("https://cdn.bite.example/reviews/880/1.webp");
		assertThat(first.reviewId()).isEqualTo(880L);
		assertThat(first.sortOrder()).isEqualTo(1);
		assertThat(first.createdAt().toString()).isEqualTo("2026-12-06T16:10:02+09:00");
		assertThat(response.items().get(1).sortOrder()).isEqualTo(2);
	}

	@Test
	@DisplayName("page·size 와 가게 ID 를 조회 조건으로 매퍼에 넘긴다")
	void passesCondition() {
		storeExists(StoreStatus.OPEN);
		when(mapper.findPhotos(any())).thenReturn(List.of());
		when(mapper.countPhotos(any())).thenReturn(0L);

		service.list(STORE_ID, 2, 10);

		ArgumentCaptor<StorePhotoCondition> captor = ArgumentCaptor.forClass(StorePhotoCondition.class);
		verify(mapper).findPhotos(captor.capture());
		assertThat(captor.getValue()).isEqualTo(new StorePhotoCondition(STORE_ID, 2, 10));
		assertThat(captor.getValue().offset()).isEqualTo(20);
	}

	@Test
	@DisplayName("사진이 없으면 빈 목록이고 hasNext 는 false (AC-017 사진 없음)")
	void emptyPage() {
		storeExists(StoreStatus.OPEN);
		when(mapper.findPhotos(any())).thenReturn(List.of());
		when(mapper.countPhotos(any())).thenReturn(0L);

		PageResponse<StorePhotoResponse> response = service.list(STORE_ID, null, null);

		assertThat(response.items()).isEmpty();
		assertThat(response.totalCount()).isZero();
		assertThat(response.hasNext()).isFalse();
	}

	@Test
	@DisplayName("마지막 페이지는 hasNext 가 false")
	void lastPage() {
		storeExists(StoreStatus.OPEN);
		when(mapper.findPhotos(any())).thenReturn(List.of(row(301L, 880L, 1)));
		when(mapper.countPhotos(any())).thenReturn(21L);
		when(storageFacade.toUrl(any())).thenReturn("https://cdn.bite.example/x.webp");

		PageResponse<StorePhotoResponse> response = service.list(STORE_ID, 1, 20);

		assertThat(response.hasNext()).isFalse();
	}

	@Test
	@DisplayName("폐업 가게도 조회된다")
	void closedStoreIsListed() {
		storeExists(StoreStatus.CLOSED);
		when(mapper.findPhotos(any())).thenReturn(List.of());
		when(mapper.countPhotos(any())).thenReturn(0L);

		assertThat(service.list(STORE_ID, null, null).items()).isEmpty();
	}

	@Test
	@DisplayName("없는 가게는 STORE_NOT_FOUND 이고 사진을 조회하지 않는다 (AC-017-03)")
	void storeNotFound() {
		when(storeQueryService.findLocation(STORE_ID)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> service.list(STORE_ID, null, null)).isInstanceOfSatisfying(BusinessException.class,
			e -> assertThat(e.getErrorCode()).isEqualTo(StoreErrorCode.STORE_NOT_FOUND));
		verify(mapper, never()).findPhotos(any());
		verify(mapper, never()).countPhotos(any());
	}

	@Test
	@DisplayName("가게 확인이 페이지 검증보다 먼저다(없는 가게 + 잘못된 size 면 STORE_NOT_FOUND)")
	void storeCheckComesBeforePageValidation() {
		when(storeQueryService.findLocation(STORE_ID)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> service.list(STORE_ID, 0, 51)).isInstanceOfSatisfying(BusinessException.class,
			e -> assertThat(e.getErrorCode()).isEqualTo(StoreErrorCode.STORE_NOT_FOUND));
	}

	@Test
	@DisplayName("가게 ID 가 1 미만이면 DB 를 보지 않고 INVALID_INPUT")
	void invalidStoreIdSkipsLookup() {
		assertThatThrownBy(() -> service.list(0L, null, null)).isInstanceOfSatisfying(BusinessException.class,
			e -> assertThat(e.getErrorCode()).isEqualTo(GlobalErrorCode.INVALID_INPUT));
		verify(storeQueryService, never()).findLocation(any());
	}

	@Test
	@DisplayName("가게가 있어도 size 가 범위 밖이면 INVALID_INPUT 이고 사진을 조회하지 않는다")
	void invalidSize() {
		storeExists(StoreStatus.OPEN);

		assertThatThrownBy(() -> service.list(STORE_ID, 0, 0)).isInstanceOfSatisfying(BusinessException.class,
			e -> assertThat(e.getErrorCode()).isEqualTo(GlobalErrorCode.INVALID_INPUT));
		verify(mapper, never()).findPhotos(any());
	}
}
