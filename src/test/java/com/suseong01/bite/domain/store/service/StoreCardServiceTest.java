package com.suseong01.bite.domain.store.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.suseong01.bite.domain.common.facade.CommonFacade;
import com.suseong01.bite.domain.common.facade.CommonStorageFacade;
import com.suseong01.bite.domain.store.dto.StoreCardResponse;
import com.suseong01.bite.domain.store.dto.StoreCardRow;
import com.suseong01.bite.domain.store.dto.StoreImageSource;
import com.suseong01.bite.domain.store.dto.StoreImageTarget;
import com.suseong01.bite.domain.store.dto.StoreStatus;
import com.suseong01.bite.domain.store.dto.StoreThumbnailRow;
import com.suseong01.bite.domain.store.mapper.StoreListMapper;

/**
 * 가게 카드 조립: 썸네일 URL·배지 붙이기, 폐업 포함, 쿼리 수 고정. FUNC-STORE-004, FUNC-RANKING-003
 */
class StoreCardServiceTest {

	private StoreListMapper mapper;
	private CommonStorageFacade storageFacade;
	private StoreImageLoader imageLoader;
	private StoreCardService service;

	@BeforeEach
	void setUp() {
		mapper = mock(StoreListMapper.class);
		storageFacade = mock(CommonStorageFacade.class);
		when(storageFacade.toUrl("reviews/a.webp")).thenReturn("https://cdn.test/reviews/a.webp");
		CommonFacade commonFacade = mock(CommonFacade.class);
		when(commonFacade.findAreaName("서울 마포구 합정동 1", "서울 마포구 양화로 1")).thenReturn("합정");
		imageLoader = mock(StoreImageLoader.class);
		service = new StoreCardService(mapper, new StoreBadgeService(mapper), storageFacade, commonFacade,
			imageLoader);
	}

	private static StoreCardRow row(long id, StoreStatus status) {
		return StoreCardRow.builder().storeId(id).name("가게" + id).categoryName("일식").regionName("마포구")
			.jibunAddress("서울 마포구 합정동 1").roadAddress("서울 마포구 양화로 1")
			.weightedScore(new BigDecimal("4.312")).reviewCount(57).status(status).build();
	}

	@Test
	@DisplayName("ID 목록으로 카드를 만들고 폐업 가게도 status=CLOSED 로 포함한다. 썸네일은 전체 URL, 없으면 null")
	void findCardsByIds() {
		when(mapper.findCardsByIds(List.of(1L, 2L))).thenReturn(List.of(row(1, StoreStatus.OPEN),
			row(2, StoreStatus.CLOSED)));
		when(mapper.findThumbnails(List.of(1L, 2L))).thenReturn(List.of(new StoreThumbnailRow(1L, "reviews/a.webp")));

		Map<Long, StoreCardResponse> cards = service.findCards(List.of(1L, 2L));

		assertThat(cards).containsOnlyKeys(1L, 2L);
		assertThat(cards.get(1L).thumbnailUrl()).isEqualTo("https://cdn.test/reviews/a.webp");
		assertThat(cards.get(2L).thumbnailUrl()).isNull();
		assertThat(cards.get(1L).areaName()).isEqualTo("합정");
		assertThat(cards.get(2L).status()).isEqualTo(StoreStatus.CLOSED);
		assertThat(cards.get(1L).badges()).isNotNull();
		assertThat(cards.get(1L).badges().ranking()).isNull();
	}

	@Test
	@DisplayName("리뷰 사진이 우선이고, 없는 가게만 TourAPI 사진을 찾아 출처를 표시한다")
	void tourImageWhenNoReviewPhoto() {
		List<StoreImageTarget> targets = List.of(StoreImageTarget.builder().storeId(2L).build(),
			StoreImageTarget.builder().storeId(3L).build());
		when(mapper.findCardsByIds(List.of(1L, 2L, 3L))).thenReturn(List.of(row(1, StoreStatus.OPEN),
			row(2, StoreStatus.OPEN), row(3, StoreStatus.OPEN)));
		when(mapper.findThumbnails(List.of(1L, 2L, 3L)))
			.thenReturn(List.of(new StoreThumbnailRow(1L, "reviews/a.webp")));
		when(mapper.findImageTargets(List.of(2L, 3L))).thenReturn(targets);
		when(imageLoader.load(targets)).thenReturn(Map.of(2L, "https://img.test/2.jpg"));

		Map<Long, StoreCardResponse> cards = service.findCards(List.of(1L, 2L, 3L));

		assertThat(cards.get(1L).thumbnailSource()).isEqualTo(StoreImageSource.REVIEW);
		assertThat(cards.get(2L).thumbnailUrl()).isEqualTo("https://img.test/2.jpg");
		assertThat(cards.get(2L).thumbnailSource()).isEqualTo(StoreImageSource.TOUR_API);
		assertThat(cards.get(3L).thumbnailUrl()).isNull();
		assertThat(cards.get(3L).thumbnailSource()).isNull();
	}

	@Test
	@DisplayName("가게가 몇 곳이든 본문·썸네일·배지 쿼리는 한 번씩만 부른다")
	void queryCountIsFixed() {
		when(mapper.findCardsByIds(anyList())).thenReturn(List.of(row(1, StoreStatus.OPEN), row(2, StoreStatus.OPEN),
			row(3, StoreStatus.OPEN)));

		service.findCards(List.of(1L, 2L, 3L));

		verify(mapper, times(1)).findCardsByIds(anyList());
		verify(mapper, times(1)).findThumbnails(anyList());
		verify(mapper, times(1)).findImageTargets(anyList());
		verify(mapper, times(1)).findRankingBadges(anyList());
		verify(mapper, times(1)).findBite100Badges(anyList());
		verify(mapper, times(1)).findAwards(anyList());
	}

	@Test
	@DisplayName("ID 가 비어 있으면 쿼리 없이 빈 맵이고, 없는 ID 는 결과에서 빠진다")
	void emptyAndMissing() {
		assertThat(service.findCards(List.of())).isEmpty();
		verify(mapper, never()).findCardsByIds(anyList());

		when(mapper.findCardsByIds(List.of(9L))).thenReturn(List.of());
		assertThat(service.findCards(List.of(9L))).isEmpty();
		verify(mapper, never()).findThumbnails(anyList());
	}
}
