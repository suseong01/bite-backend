package com.suseong01.bite.domain.ranking.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.suseong01.bite.domain.ranking.dto.RankingTrendKeywordRow;
import com.suseong01.bite.domain.ranking.dto.RankingTrendRankRow;
import com.suseong01.bite.domain.ranking.dto.RankingTrendResponse;
import com.suseong01.bite.domain.ranking.mapper.RankingMapper;
import com.suseong01.bite.domain.store.dto.StoreBadgesResponse;
import com.suseong01.bite.domain.store.dto.StoreCardResponse;
import com.suseong01.bite.domain.store.dto.StoreStatus;
import com.suseong01.bite.domain.store.facade.StoreFacade;
import com.suseong01.bite.global.exception.BusinessException;

/**
 * 트렌드 조회: 순위 변동·키워드·빈 결과. FUNC-RANKING-010 (AC-RANKING-010-02·04·05)
 */
class RankingTrendServiceTest {

	private static final LocalDate TODAY = LocalDate.of(2026, 12, 22);
	private static final LocalDate YESTERDAY = LocalDate.of(2026, 12, 21);

	private RankingMapper mapper;
	private StoreFacade storeFacade;
	private RankingTrendService service;

	@BeforeEach
	void setUp() {
		mapper = mock(RankingMapper.class);
		storeFacade = mock(StoreFacade.class);
		when(mapper.findRegionName(1)).thenReturn("전국");
		service = new RankingTrendService(new RankingListValidator(mapper), mapper, storeFacade);
	}

	private static StoreCardResponse card(long id) {
		return new StoreCardResponse(id, "가게" + id, "일식", null, "마포구", null, null, null, null, new BigDecimal("4.300"), 20,
			StoreStatus.OPEN, new StoreBadgesResponse(null, List.of(), List.of()));
	}

	private void stubToday() {
		when(mapper.findLatestTrendDate()).thenReturn(TODAY);
		when(mapper.findTrendRankings(TODAY, 1))
			.thenReturn(List.of(new RankingTrendRankRow(1, 10L, 14), new RankingTrendRankRow(2, 20L, 9)));
		when(storeFacade.findCards(List.of(10L, 20L))).thenReturn(Map.of(10L, card(10), 20L, card(20)));
	}

	@Test
	@DisplayName("어제 3위였다가 1위면 rankChange=2, 없던 가게는 isNew=true 이고 키워드를 함께 담는다")
	void rankChangeAndKeywords() {
		stubToday();
		when(mapper.findPreviousTrendDate(TODAY)).thenReturn(YESTERDAY);
		when(mapper.findTrendRankings(YESTERDAY, 1)).thenReturn(List.of(new RankingTrendRankRow(3, 10L, 5)));
		when(mapper.findTrendKeywords(TODAY, 1))
			.thenReturn(List.of(new RankingTrendKeywordRow(1, "THEME", "연말 모임", 4, 31)));

		RankingTrendResponse response = service.trend(null);

		assertThat(response.items()).extracting(RankingTrendResponse.Item::rankChange).containsExactly(2, null);
		assertThat(response.items()).extracting(RankingTrendResponse.Item::isNew).containsExactly(false, true);
		assertThat(response.items()).extracting(RankingTrendResponse.Item::newReviewCount).containsExactly(14, 9);
		assertThat(response.keywords())
			.containsExactly(new RankingTrendResponse.Keyword(1, "THEME", "연말 모임", 4, 31));
	}

	@Test
	@DisplayName("직전 기준일이 없으면 변동 없음이고 신규도 아니다")
	void noPreviousDate() {
		stubToday();

		assertThat(service.trend(1).items()).allSatisfy(item -> {
			assertThat(item.rankChange()).isNull();
			assertThat(item.isNew()).isFalse();
		});
	}

	@Test
	@DisplayName("배치 전이면 기준일 없이 빈 목록이다")
	void beforeFirstBatch() {
		RankingTrendResponse response = service.trend(null);

		assertThat(response.rankingDate()).isNull();
		assertThat(response.items()).isEmpty();
		assertThat(response.keywords()).isEmpty();
	}

	@Test
	@DisplayName("없는 지역은 INVALID_INPUT")
	void unknownRegion() {
		assertThatThrownBy(() -> service.trend(9999)).isInstanceOf(BusinessException.class);
	}
}
