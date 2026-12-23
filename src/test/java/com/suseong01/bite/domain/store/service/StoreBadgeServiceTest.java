package com.suseong01.bite.domain.store.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.suseong01.bite.domain.store.dto.StoreAwardBadgeRow;
import com.suseong01.bite.domain.store.dto.StoreAwardType;
import com.suseong01.bite.domain.store.dto.StoreBadgesResponse;
import com.suseong01.bite.domain.store.dto.StoreBite100BadgeRow;
import com.suseong01.bite.domain.store.dto.StoreRankingBadgeRow;
import com.suseong01.bite.domain.store.mapper.StoreListMapper;

/**
 * 가게 배지 조립(목록 카드·가게 상세 공용). FUNC-STORE-004, FUNC-STORE-008
 */
class StoreBadgeServiceTest {

	private StoreListMapper mapper;
	private StoreBadgeService service;

	@BeforeEach
	void setUp() {
		mapper = mock(StoreListMapper.class);
		service = new StoreBadgeService(mapper);
	}

	@Test
	@DisplayName("랭킹·BITE 100·수상 배지가 가게별로 붙고 배지 종류마다 쿼리는 한 번씩이다")
	void buildsBadgesPerStore() {
		when(mapper.findRankingBadges(anyList())).thenReturn(List.of(
			StoreRankingBadgeRow.builder().storeId(1024L).regionName("마포구").categoryName("일식").rankNo(2).build()));
		when(mapper.findBite100Badges(anyList())).thenReturn(List.of(
			StoreBite100BadgeRow.builder().storeId(1024L).awardYear(2026).regionName("서울").categoryName("일식")
				.consecutiveYears(2).build(),
			StoreBite100BadgeRow.builder().storeId(1024L).awardYear(2026).regionName("서울").categoryName("전체")
				.consecutiveYears(1).build()));
		when(mapper.findAwards(anyList())).thenReturn(List.of(
			StoreAwardBadgeRow.builder().storeId(1024L).awardType(StoreAwardType.MICHELIN).grade("빕구르망")
				.awardYear(2025).build()));

		Map<Long, StoreBadgesResponse> badges = service.findBadges(List.of(1024L, 2210L));

		StoreBadgesResponse first = badges.get(1024L);
		assertThat(first.ranking()).isEqualTo(new StoreBadgesResponse.Ranking("마포구", "일식", 2));
		assertThat(first.bite100()).containsExactly(
			new StoreBadgesResponse.Bite100(2026, "서울", "일식", 2),
			new StoreBadgesResponse.Bite100(2026, "서울", "전체", 1));
		assertThat(first.awards()).containsExactly(
			new StoreBadgesResponse.Award(StoreAwardType.MICHELIN, "빕구르망", 2025));
		verify(mapper).findRankingBadges(List.of(1024L, 2210L));
		verify(mapper).findBite100Badges(List.of(1024L, 2210L));
		verify(mapper).findAwards(List.of(1024L, 2210L));
	}

	@Test
	@DisplayName("배지가 없는 가게도 항목이 있고 ranking 은 null, bite100·awards 는 빈 목록이다")
	void storeWithoutBadges() {
		when(mapper.findRankingBadges(anyList())).thenReturn(List.of());
		when(mapper.findBite100Badges(anyList())).thenReturn(List.of());
		when(mapper.findAwards(anyList())).thenReturn(List.of());

		StoreBadgesResponse badges = service.findBadges(List.of(2210L)).get(2210L);

		assertThat(badges.ranking()).isNull();
		assertThat(badges.bite100()).isEmpty();
		assertThat(badges.awards()).isEmpty();
	}

	@Test
	@DisplayName("다른 가게의 배지가 섞이지 않는다")
	void badgesStaySeparatedByStore() {
		when(mapper.findRankingBadges(anyList())).thenReturn(List.of(
			StoreRankingBadgeRow.builder().storeId(1L).regionName("마포구").categoryName("일식").rankNo(1).build()));
		when(mapper.findBite100Badges(anyList())).thenReturn(List.of());
		when(mapper.findAwards(anyList())).thenReturn(List.of(
			StoreAwardBadgeRow.builder().storeId(2L).awardType(StoreAwardType.BLUE_RIBBON).grade("2리본")
				.awardYear(2024).build()));

		Map<Long, StoreBadgesResponse> badges = service.findBadges(List.of(1L, 2L));

		assertThat(badges.get(1L).ranking()).isNotNull();
		assertThat(badges.get(1L).awards()).isEmpty();
		assertThat(badges.get(2L).ranking()).isNull();
		assertThat(badges.get(2L).awards()).hasSize(1);
	}

	@Test
	@DisplayName("랭킹 행이 가게당 둘 이상 와도 첫 값만 쓴다")
	void firstRankingWins() {
		when(mapper.findRankingBadges(anyList())).thenReturn(List.of(
			StoreRankingBadgeRow.builder().storeId(1L).regionName("마포구").categoryName("일식").rankNo(2).build(),
			StoreRankingBadgeRow.builder().storeId(1L).regionName("서울").categoryName("전체").rankNo(9).build()));
		when(mapper.findBite100Badges(anyList())).thenReturn(List.of());
		when(mapper.findAwards(anyList())).thenReturn(List.of());

		assertThat(service.findBadges(List.of(1L)).get(1L).ranking().rank()).isEqualTo(2);
	}

	@Test
	@DisplayName("가게 ID 가 비어 있으면 쿼리 없이 빈 맵")
	void emptyIdsSkipQueries() {
		assertThat(service.findBadges(List.of())).isEmpty();

		verify(mapper, never()).findRankingBadges(anyList());
		verify(mapper, never()).findBite100Badges(anyList());
		verify(mapper, never()).findAwards(anyList());
	}
}
