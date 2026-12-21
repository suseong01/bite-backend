package com.suseong01.bite.domain.review.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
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

import com.suseong01.bite.domain.review.dto.ReviewScoreBatchResult;
import com.suseong01.bite.domain.review.dto.ReviewStoreScoreAggregateRow;
import com.suseong01.bite.domain.review.dto.ReviewStoreScoreUpsertRow;
import com.suseong01.bite.domain.review.mapper.ReviewScoreMapper;

/**
 * 가게 가중 평점 계산. FUNC-RANKING-007 AC-RANKING-007-01·02·07~10
 */
class StoreScoreServiceTest {

	private ReviewScoreMapper mapper;
	private StoreScoreService service;

	@BeforeEach
	void setUp() {
		mapper = mock(ReviewScoreMapper.class);
		service = new StoreScoreService(mapper, ReviewScoreProperties.defaults());
	}

	private ReviewStoreScoreAggregateRow agg(long store, int reviewCount, double weightSum, double weightedSum,
		double rawAvg) {
		return ReviewStoreScoreAggregateRow.builder().storeId(store).reviewCount(reviewCount)
			.reviewerCount(reviewCount).weightSum(weightSum).weightedSum(weightedSum).rawAvg(rawAvg).build();
	}

	@Test
	@DisplayName("AC-007-01: 리뷰 5건 이상이 모두 5.0이어도 가중 평점은 5.0보다 전체 평균 쪽이다")
	void allFiveStarsPulledToGlobal() {
		double score = service.score(agg(1, 5, 5.0, 25.0, 5.0), 3.8);

		// (5 × 3.8 + 25) / (5 + 5) = 4.4
		assertThat(score).isCloseTo(4.4, within(1e-9)).isLessThan(5.0);
	}

	@Test
	@DisplayName("AC-007-02: 같은 별점이라도 가중치가 큰 리뷰가 더 크게 반영된다")
	void heavierWeightCountsMore() {
		// 5건: 4.0 이 4건, 1.0 이 1건. 1.0 쪽에 가중치를 더 주면 점수가 낮다
		double heavyOnHigh = service.score(agg(1, 5, 11.0, 3 * 4.0 * 4 + 1.0 * 1, 0), 3.8);
		double heavyOnLow = service.score(agg(1, 5, 11.0, 1 * 4.0 * 4 + 3.0 * 1, 0), 3.8);

		assertThat(heavyOnHigh).isGreaterThan(heavyOnLow);
	}

	@Test
	@DisplayName("AC-007-07: 일반 리뷰 10건에 신규 5.0 리뷰 20건이 몰려도 가중 평점 상승폭은 단순 평균 상승폭의 25% 이하다")
	void burstReviewsBarelyMoveScore() {
		double mu = 3.8;
		double before = service.score(agg(1, 10, 10.0, 10 * 4.0, 4.0), mu);
		// 몰림 감쇠 B = 1/(1+0.25×17) 에 전문도 최소 0.5 를 곱한 가중치
		double burstWeight = 0.5 / 5.25;
		double after = service.score(agg(1, 30, 10.0 + 20 * burstWeight, 10 * 4.0 + 20 * burstWeight * 5.0,
			(10 * 4.0 + 20 * 5.0) / 30), mu);

		double weightedRise = after - before;
		double plainRise = (10 * 4.0 + 20 * 5.0) / 30 - 4.0;
		assertThat(plainRise).isCloseTo(0.67, within(0.01));
		assertThat(weightedRise).isLessThanOrEqualTo(plainRise * 0.25);
	}

	@Test
	@DisplayName("AC-007-08: 반영 리뷰 1건(4.5)인 가게의 점수는 4.5다")
	void singleReviewKeepsRawRating() {
		assertThat(service.score(agg(1, 1, 0.5, 0.5 * 4.0, 4.5), 3.8)).isEqualTo(4.5);
	}

	@Test
	@DisplayName("AC-007-09: 4건이면 원래 별점의 평균이고 5건이 되면 베이지안으로 바뀐다")
	void switchesAtFiveReviews() {
		assertThat(service.score(agg(1, 4, 4.0, 4 * 4.2, 4.5), 3.8)).isEqualTo(4.5);
		assertThat(service.score(agg(1, 5, 5.0, 5 * 4.2, 4.5), 3.8)).isNotEqualTo(4.5);
	}

	@Test
	@DisplayName("AC-007-10: 가게별로 3자리 점수를 UPSERT 하고 오래된 행을 정리하며 단순 평균은 저장하지 않는다")
	void runUpsertsAndCleansUp() {
		when(mapper.findCountedReviewAverage()).thenReturn(3.8);
		when(mapper.findStoreScoreAggregates())
			.thenReturn(List.of(agg(1, 5, 5.0, 25.0, 5.0), agg(2, 1, 0.5, 2.0, 4.5)));

		ReviewScoreBatchResult result = service.run();

		@SuppressWarnings("unchecked")
		ArgumentCaptor<List<ReviewStoreScoreUpsertRow>> rows = ArgumentCaptor.forClass(List.class);
		verify(mapper).upsertStoreScores(rows.capture(), any());
		assertThat(rows.getValue()).hasSize(2);
		assertThat(rows.getValue().get(0).getWeightedScore()).hasToString("4.400");
		assertThat(rows.getValue().get(1).getWeightedScore()).hasToString("4.500");
		verify(mapper).deleteStaleStoreScores(any());
		assertThat(result.processedCount()).isEqualTo(2);
	}

	@Test
	@DisplayName("AC-007-05: 반영 리뷰가 없으면 UPSERT 없이 기존 행만 정리한다")
	void noReviewsClearsRows() {
		when(mapper.findCountedReviewAverage()).thenReturn(null);

		ReviewScoreBatchResult result = service.run();

		verify(mapper, never()).upsertStoreScores(anyList(), any());
		verify(mapper).deleteStaleStoreScores(any());
		assertThat(result.processedCount()).isZero();
	}
}
