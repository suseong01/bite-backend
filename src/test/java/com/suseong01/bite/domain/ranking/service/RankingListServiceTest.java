package com.suseong01.bite.domain.ranking.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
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

import com.suseong01.bite.domain.ranking.dto.RankingListResponse;
import com.suseong01.bite.domain.store.dto.StoreImageSource;
import com.suseong01.bite.domain.ranking.dto.RankingRankRow;
import com.suseong01.bite.domain.ranking.dto.RankingRegionRow;
import com.suseong01.bite.domain.ranking.mapper.RankingMapper;
import com.suseong01.bite.domain.store.dto.StoreBadgesResponse;
import com.suseong01.bite.domain.store.dto.StoreCardResponse;
import com.suseong01.bite.domain.store.dto.StoreStatus;
import com.suseong01.bite.domain.store.facade.StoreFacade;

/**
 * 랭킹 조회: 기준일·순위 변동·빈 결과·카드 조립. FUNC-RANKING-003 (AC-RANKING-003-01·02·03·06)
 */
class RankingListServiceTest {

	private static final LocalDate TODAY = LocalDate.of(2026, 12, 22);
	private static final LocalDate YESTERDAY = LocalDate.of(2026, 12, 21);

	private RankingMapper mapper;
	private StoreFacade storeFacade;
	private RankingAreaService areaService;
	private RankingListService service;

	@BeforeEach
	void setUp() {
		mapper = mock(RankingMapper.class);
		storeFacade = mock(StoreFacade.class);
		areaService = mock(RankingAreaService.class);
		when(mapper.findRegionName(1)).thenReturn("전국");
		when(mapper.findRegionName(15)).thenReturn("마포구");
		when(mapper.findCategoryName(3)).thenReturn("일식");
		when(mapper.findRegion(15)).thenReturn(new RankingRegionRow("마포구", "SIGUNGU", "서울특별시"));
		service = new RankingListService(new RankingListValidator(mapper), mapper, storeFacade, areaService);
	}

	private static RankingRankRow rank(int rankNo, long storeId) {
		return new RankingRankRow(rankNo, storeId);
	}

	private static StoreCardResponse card(long id, StoreStatus status) {
		return new StoreCardResponse(id, "가게" + id, "일식", null, "마포구", null, null, null, null, new BigDecimal("4.300"), 20,
			status, new StoreBadgesResponse(null, List.of(), List.of()));
	}

	private void stub(LocalDate latest, LocalDate previous, List<RankingRankRow> today, List<RankingRankRow> before,
		long... storeIds) {
		when(mapper.findLatestRankingDate()).thenReturn(latest);
		when(mapper.findPreviousRankingDate(latest)).thenReturn(previous);
		when(mapper.findRankings(latest, 1, 0, 10)).thenReturn(today);
		if (previous != null) {
			when(mapper.findRankings(previous, 1, 0, 100)).thenReturn(before);
		}
		Map<Long, StoreCardResponse> cards = new java.util.LinkedHashMap<>();
		for (long id : storeIds) {
			cards.put(id, card(id, StoreStatus.OPEN));
		}
		when(storeFacade.findCards(anyList())).thenReturn(cards);
	}

	@Test
	@DisplayName("AC-003-02: 3위였다가 1위면 rankChange=2, 어제 목록에 없던 가게는 isNew=true·rankChange=null, 그대로면 0")
	void rankChangeAndNew() {
		stub(TODAY, YESTERDAY, List.of(rank(1, 10), rank(2, 20), rank(3, 30)),
			List.of(rank(1, 20), rank(2, 99), rank(3, 10)), 10, 20, 30);

		RankingListResponse response = service.list(null, null, null);

		List<RankingListResponse.Item> items = response.items();
		assertThat(items).extracting(RankingListResponse.Item::rank).containsExactly(1, 2, 3);
		assertThat(items.get(0).rankChange()).isEqualTo(2);
		assertThat(items.get(0).isNew()).isFalse();
		assertThat(items.get(1).rankChange()).isEqualTo(-1);
		assertThat(items.get(2).rankChange()).isNull();
		assertThat(items.get(2).isNew()).isTrue();
	}

	@Test
	@DisplayName("순위가 같으면 rankChange=0 이다")
	void unchangedRank() {
		stub(TODAY, YESTERDAY, List.of(rank(1, 10)), List.of(rank(1, 10)), 10);

		RankingListResponse.Item item = service.list(null, null, null).items().get(0);

		assertThat(item.rankChange()).isZero();
		assertThat(item.isNew()).isFalse();
	}

	@Test
	@DisplayName("직전 기준일 자체가 없으면 모든 항목이 rankChange=null·isNew=false 이다")
	void noPreviousDate() {
		stub(TODAY, null, List.of(rank(1, 10), rank(2, 20)), List.of(), 10, 20);

		List<RankingListResponse.Item> items = service.list(null, null, null).items();

		assertThat(items).allSatisfy(item -> {
			assertThat(item.rankChange()).isNull();
			assertThat(item.isNew()).isFalse();
		});
	}

	@Test
	@DisplayName("Top10 조회도 직전 Top100 과 비교해, 어제 11위였던 가게가 신규로 표시되지 않는다")
	void comparesAgainstPreviousTop100() {
		stub(TODAY, YESTERDAY, List.of(rank(8, 10)), List.of(rank(15, 10)), 10);

		RankingListResponse.Item item = service.list(null, null, null).items().get(0);

		assertThat(item.rankChange()).isEqualTo(7);
		assertThat(item.isNew()).isFalse();
		verify(mapper).findRankings(YESTERDAY, 1, 0, 100);
	}

	@Test
	@DisplayName("AC-003-01: 기준일·지역·카테고리 이름·배치 완료 시각(+09:00)과 순서대로의 가게 카드를 담는다")
	void responseFields() {
		stub(TODAY, YESTERDAY, List.of(rank(1, 10), rank(2, 20)), List.of(), 10, 20);
		when(mapper.findRankingFinishedAt(TODAY)).thenReturn(LocalDateTime.of(2026, 12, 22, 2, 31, 12));

		RankingListResponse response = service.list(null, null, null);

		assertThat(response.rankingDate()).isEqualTo(TODAY);
		assertThat(response.calculatedAt().toString()).isEqualTo("2026-12-22T02:31:12+09:00");
		assertThat(response.region()).isEqualTo(new RankingListResponse.Region(1, "전국"));
		assertThat(response.category()).isEqualTo(new RankingListResponse.Category(0, "전체"));
		assertThat(response.items()).extracting(i -> i.store().card().storeId()).containsExactly(10L, 20L);
	}

	@Test
	@DisplayName("지역·카테고리·limit 을 그대로 조회에 쓴다")
	void usesRequestedCondition() {
		when(mapper.findLatestRankingDate()).thenReturn(TODAY);
		when(mapper.findRankings(TODAY, 15, 3, 100)).thenReturn(List.of(rank(1, 10)));
		when(storeFacade.findCards(anyList())).thenReturn(Map.of(10L, card(10, StoreStatus.OPEN)));

		RankingListResponse response = service.list(15, 3, 100);

		assertThat(response.region().name()).isEqualTo("마포구");
		assertThat(response.category()).isEqualTo(new RankingListResponse.Category(3, "일식"));
		assertThat(response.items()).hasSize(1);
	}

	@Test
	@DisplayName("AC-003-03: 조합에 순위가 없으면 items 가 빈 목록이고 기준일은 담긴다. 가게 카드·직전 조회는 부르지 않는다")
	void emptyCombination() {
		when(mapper.findLatestRankingDate()).thenReturn(TODAY);
		when(mapper.findRankings(TODAY, 1, 0, 10)).thenReturn(List.of());

		RankingListResponse response = service.list(null, null, null);

		assertThat(response.rankingDate()).isEqualTo(TODAY);
		assertThat(response.items()).isEmpty();
		verify(mapper, never()).findPreviousRankingDate(TODAY);
		verify(storeFacade, never()).findCards(anyList());
	}

	@Test
	@DisplayName("첫 랭킹 배치 전: rankingDate·calculatedAt 이 null 이고 items 는 빈 목록이다")
	void beforeFirstBatch() {
		when(mapper.findLatestRankingDate()).thenReturn(null);

		RankingListResponse response = service.list(null, null, null);

		assertThat(response.rankingDate()).isNull();
		assertThat(response.calculatedAt()).isNull();
		assertThat(response.items()).isEmpty();
		assertThat(response.region().name()).isEqualTo("전국");
		verify(mapper, never()).findRankings(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.anyInt(),
			org.mockito.ArgumentMatchers.anyInt(), org.mockito.ArgumentMatchers.anyInt());
	}

	@Test
	@DisplayName("AC-003-06: 가장 최근 기준일 행을 쓰므로 오늘 배치가 실패했으면 어제 결과가 나온다")
	void usesLatestAvailableDate() {
		stub(YESTERDAY, null, List.of(rank(1, 10)), List.of(), 10);

		assertThat(service.list(null, null, null).rankingDate()).isEqualTo(YESTERDAY);
	}

	@Test
	@DisplayName("폐업 가게도 목록에 그대로 두고 status=CLOSED 로 내려 보낸다. 쿼리 수는 가게 수와 무관하다")
	void closedStoreStaysAndQueryCountFixed() {
		when(mapper.findLatestRankingDate()).thenReturn(TODAY);
		when(mapper.findRankings(TODAY, 1, 0, 10)).thenReturn(List.of(rank(1, 10), rank(2, 20), rank(3, 30)));
		when(storeFacade.findCards(anyList())).thenReturn(Map.of(10L, card(10, StoreStatus.OPEN),
			20L, card(20, StoreStatus.CLOSED), 30L, card(30, StoreStatus.OPEN)));

		RankingListResponse response = service.list(null, null, null);

		assertThat(response.items().get(1).store().card().status()).isEqualTo(StoreStatus.CLOSED);
		verify(storeFacade, times(1)).findCards(anyList());
	}

	@Test
	@DisplayName("카드를 만들 수 없는 가게는 순위에서 건너뛴다")
	void skipsStoreWithoutCard() {
		stub(TODAY, null, List.of(rank(1, 10), rank(2, 20)), List.of(), 20);

		List<RankingListResponse.Item> items = service.list(null, null, null).items();

		assertThat(items).hasSize(1);
		assertThat(items.get(0).store().card().storeId()).isEqualTo(20L);
	}

	@Test
	@DisplayName("동네 랭킹은 후보 순서대로 1위부터 매기고 순위 변동을 주지 않는다")
	void areaRanking() {
		when(mapper.findLatestRankingDate()).thenReturn(TODAY);
		when(areaService.findStoreIds(15, "홍대", 0, 10)).thenReturn(List.of(20L, 10L));
		when(storeFacade.findCards(List.of(20L, 10L)))
			.thenReturn(Map.of(10L, card(10, StoreStatus.OPEN), 20L, card(20, StoreStatus.OPEN)));

		RankingListResponse response = service.listByArea(15, "홍대", null, null);

		assertThat(response.items()).extracting(RankingListResponse.Item::rank).containsExactly(1, 2);
		assertThat(response.items()).extracting(item -> item.store().card().storeId()).containsExactly(20L, 10L);
		assertThat(response.items()).allSatisfy(item -> {
			assertThat(item.rankChange()).isNull();
			assertThat(item.isNew()).isFalse();
		});
		verify(mapper, never()).findPreviousRankingDate(TODAY);
	}

	@Test
	@DisplayName("가게마다 사진을 최대 5장 담고, 사진이 없는 가게는 빈 목록이다")
	void photos() {
		stub(TODAY, null, List.of(rank(1, 10), rank(2, 20)), List.of(), 10, 20);
		when(storeFacade.findPhotoUrls(List.of(10L, 20L), 5)).thenReturn(Map.of(10L, List.of("a", "b")));

		List<RankingListResponse.Item> items = service.list(null, null, null).items();

		assertThat(items.get(0).store().thumbnailUrls()).containsExactly("a", "b");
		assertThat(items.get(1).store().thumbnailUrls()).isEmpty();
	}

	@Test
	@DisplayName("리뷰 사진이 없고 카드에 TourAPI 사진이 있으면 사진 목록에 그 한 장을 담는다")
	void tourImageInPhotoList() {
		stub(TODAY, null, List.of(rank(1, 10)), List.of(), 10);
		when(storeFacade.findCards(anyList())).thenReturn(Map.of(10L, new StoreCardResponse(10L, "가게", "일식", null,
			"마포구", null, null, "https://img.test/1.jpg", StoreImageSource.TOUR_API, null, 0, StoreStatus.OPEN,
			new StoreBadgesResponse(null, List.of(), List.of()))));

		List<RankingListResponse.Item> items = service.list(null, null, null).items();

		assertThat(items.get(0).store().thumbnailUrls()).containsExactly("https://img.test/1.jpg");
	}

	@Test
	@DisplayName("동네 랭킹에도 사진 목록을 담는다")
	void areaRankingPhotos() {
		when(mapper.findLatestRankingDate()).thenReturn(TODAY);
		when(areaService.findStoreIds(15, "홍대", 0, 10)).thenReturn(List.of(10L));
		when(storeFacade.findCards(List.of(10L))).thenReturn(Map.of(10L, card(10, StoreStatus.OPEN)));
		when(storeFacade.findPhotoUrls(List.of(10L), 5)).thenReturn(Map.of(10L, List.of("a")));

		RankingListResponse response = service.listByArea(15, "홍대", null, null);

		assertThat(response.items().get(0).store().thumbnailUrls()).containsExactly("a");
	}

	@Test
	@DisplayName("첫 랭킹 배치 전에는 동네 랭킹도 빈 목록이다")
	void areaRankingBeforeFirstBatch() {
		RankingListResponse response = service.listByArea(15, "홍대", null, null);

		assertThat(response.rankingDate()).isNull();
		assertThat(response.items()).isEmpty();
		verify(areaService, never()).findStoreIds(15, "홍대", 0, 10);
	}
}
