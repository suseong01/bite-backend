package com.suseong01.bite.domain.ranking.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.suseong01.bite.domain.common.facade.CommonFacade;
import com.suseong01.bite.domain.ranking.dto.RankingAreaCandidateRow;
import com.suseong01.bite.domain.ranking.dto.RankingAreaListResponse;
import com.suseong01.bite.domain.ranking.mapper.RankingMapper;

/**
 * 동네 목록 묶기·정렬과 동네 랭킹 거르기. FUNC-RANKING-003
 */
class RankingAreaServiceTest {

	private RankingMapper mapper;
	private RankingAreaService service;

	@BeforeEach
	void setUp() {
		mapper = mock(RankingMapper.class);
		CommonFacade commonFacade = mock(CommonFacade.class);
		// 테스트에서는 지번 주소 자리에 동네 이름을 바로 넣는다
		when(commonFacade.findAreaName(any(), any())).thenAnswer(invocation -> invocation.getArgument(0));
		service = new RankingAreaService(mock(RankingListValidator.class), mapper, new RankingProperties(10, 8),
			commonFacade);
	}

	private static RankingAreaCandidateRow row(long storeId, int regionId, String areaName) {
		return new RankingAreaCandidateRow(storeId, regionId, areaName, null);
	}

	@Test
	@DisplayName("시군구·동네별로 세어 가게 많은 순으로 주고, 동네를 모르는 가게는 뺀다")
	void findAreas() {
		when(mapper.findAreaCandidates(2, 0, 10, 8)).thenReturn(List.of(row(1, 11, "신사"), row(2, 12, "신사"),
			row(3, 12, "신사"), row(4, 11, null), row(5, 11, "논현")));

		RankingAreaListResponse response = service.findAreas(2, null);

		assertThat(response.items()).containsExactly(new RankingAreaListResponse.Item(12, "신사", 2),
			new RankingAreaListResponse.Item(11, "논현", 1), new RankingAreaListResponse.Item(11, "신사", 1));
	}

	@Test
	@DisplayName("동네 가게만 후보 순서를 지켜 limit 개까지 고른다")
	void findStoreIds() {
		when(mapper.findAreaCandidates(11, 3, 10, 8)).thenReturn(
			List.of(row(5, 11, "홍대"), row(4, 11, "합정"), row(3, 11, null), row(2, 11, "홍대"), row(1, 11, "홍대")));

		assertThat(service.findStoreIds(11, "홍대", 3, 2)).containsExactly(5L, 2L);
	}
}
