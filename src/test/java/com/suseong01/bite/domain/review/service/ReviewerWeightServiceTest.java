package com.suseong01.bite.domain.review.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.suseong01.bite.domain.review.dto.ReviewFollowerCountRow;
import com.suseong01.bite.domain.review.dto.ReviewScoreBatchResult;
import com.suseong01.bite.domain.review.dto.ReviewScoreInputRow;
import com.suseong01.bite.domain.review.mapper.ReviewScoreMapper;

/**
 * 리뷰어 가중치 산정 배치 흐름. FUNC-RANKING-006 AC-RANKING-006-04·06·11
 */
class ReviewerWeightServiceTest {

	private ReviewScoreMapper mapper;
	private ReviewBiteAverageCache cache;
	private ReviewerWeightService service;

	@BeforeEach
	void setUp() {
		mapper = mock(ReviewScoreMapper.class);
		cache = new ReviewBiteAverageCache();
		service = new ReviewerWeightService(mapper, new ReviewerWeightCalculator(ReviewScoreProperties.defaults()),
			cache);
	}

	private ReviewScoreInputRow review(long id, long member, long store, double rating) {
		return ReviewScoreInputRow.builder().reviewId(id).memberId(member).storeId(store).categoryId(1)
			.rating(rating).createdAt(LocalDateTime.of(2026, 12, 1, 12, 0)).build();
	}

	@Test
	@DisplayName("계산 결과를 세 테이블에 UPSERT 하고 오래된 행을 정리하며 BITE 평균 캐시를 갱신한다")
	void runStoresResultAndUpdatesCache() {
		when(mapper.findCountedReviews()).thenReturn(List.of(review(1, 1, 1, 4.0), review(2, 2, 1, 2.0)));
		when(mapper.findFollowerCounts()).thenReturn(List.of(new ReviewFollowerCountRow(1L, 3)));

		ReviewScoreBatchResult result = service.run();

		verify(mapper).upsertReviewerStats(anyList(), any());
		verify(mapper).upsertReviewerExpertise(anyList(), any());
		verify(mapper).upsertReviewWeights(anyList(), any());
		verify(mapper).deleteStaleReviewerStats(any());
		verify(mapper).deleteStaleReviewerExpertise(any());
		verify(mapper).deleteStaleReviewWeights(any());
		assertThat(cache.get()).isEqualByComparingTo(new BigDecimal("3.000"));
		assertThat(result.processedCount()).isEqualTo(2);
	}

	@Test
	@DisplayName("반영 리뷰가 0건이면 UPSERT 없이 세 테이블을 비우고 BITE 평균 캐시는 null 이다")
	void noReviewsClearsEverything() {
		cache.update(new BigDecimal("3.700"));
		when(mapper.findCountedReviews()).thenReturn(List.of());

		ReviewScoreBatchResult result = service.run();

		verify(mapper, never()).upsertReviewerStats(anyList(), any());
		verify(mapper, never()).upsertReviewWeights(anyList(), any());
		verify(mapper).deleteStaleReviewerStats(any());
		verify(mapper).deleteStaleReviewerExpertise(any());
		verify(mapper).deleteStaleReviewWeights(any());
		assertThat(cache.get()).isNull();
		assertThat(result.processedCount()).isZero();
	}

	@Test
	@DisplayName("AC-006-06: 처리 중 예외는 밖으로 전달되고 BITE 평균 캐시는 이전 값을 유지한다")
	void failurePropagatesAndKeepsCache() {
		cache.update(new BigDecimal("3.700"));
		when(mapper.findCountedReviews()).thenReturn(List.of(review(1, 1, 1, 4.0)));
		doThrow(new IllegalStateException("db down")).when(mapper).upsertReviewWeights(anyList(), any());

		assertThatThrownBy(() -> service.run()).isInstanceOf(IllegalStateException.class);

		assertThat(cache.get()).isEqualByComparingTo(new BigDecimal("3.700"));
		verify(mapper, never()).deleteStaleReviewWeights(any());
	}
}
