package com.suseong01.bite.domain.review.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.suseong01.bite.domain.review.dto.ReviewStoreScoreAggregateRow;
import com.suseong01.bite.domain.review.dto.ReviewStoreScoreUpsertRow;
import com.suseong01.bite.domain.review.mapper.ReviewScoreMapper;

/**
 * 리뷰 쓰기 직후의 가게 평점 갱신. FUNC-RANKING-007 AC-RANKING-007-11·12
 */
class StoreScoreRefresherTest {

	private static final long STORE_ID = 1024L;

	private ReviewScoreMapper mapper;
	private StoreScoreRefresher refresher;

	@BeforeEach
	void setUp() {
		mapper = mock(ReviewScoreMapper.class);
		refresher = new StoreScoreRefresher(mapper, ReviewScoreProperties.defaults());
	}

	private void reviews(int count, double rawAvg) {
		when(mapper.findStoreScoreAggregate(STORE_ID)).thenReturn(ReviewStoreScoreAggregateRow.builder()
			.storeId(STORE_ID).reviewCount(count).reviewerCount(count).rawAvg(rawAvg).build());
	}

	@Test
	@DisplayName("AC-007-11: 반영 리뷰가 4건이면 단순 평균과 건수를 바로 저장한다")
	void savesRawAverageBelowThreshold() {
		reviews(4, 4.525);

		refresher.refresh(STORE_ID);

		@SuppressWarnings("unchecked")
		ArgumentCaptor<List<ReviewStoreScoreUpsertRow>> rows = ArgumentCaptor.forClass(List.class);
		verify(mapper).upsertStoreScores(rows.capture(), any());
		assertThat(rows.getValue()).singleElement().satisfies(row -> {
			assertThat(row.getWeightedScore()).hasToString("4.525");
			assertThat(row.getReviewCount()).isEqualTo(4);
		});
	}

	@Test
	@DisplayName("AC-007-12: 5건부터는 건드리지 않고 배치에 맡긴다")
	void leavesWeightedScoreToBatch() {
		reviews(5, 4.5);

		refresher.refresh(STORE_ID);

		verify(mapper, never()).upsertStoreScores(anyList(), any());
		verify(mapper, never()).deleteStoreScore(any());
	}

	@Test
	@DisplayName("AC-007-05: 마지막 리뷰가 사라지면 점수 행을 지운다")
	void deletesWhenNoReviews() {
		refresher.refresh(STORE_ID);

		verify(mapper).deleteStoreScore(STORE_ID);
		verify(mapper, never()).upsertStoreScores(anyList(), any());
	}
}
