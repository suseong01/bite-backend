package com.suseong01.bite.domain.review.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.suseong01.bite.domain.review.dto.ReviewRatingCountRow;
import com.suseong01.bite.domain.review.dto.ReviewRatingStats;
import com.suseong01.bite.domain.review.mapper.ReviewRatingStatMapper;

/**
 * 내 평균·BITE 평균·분포 조립. FUNC-MYP-011
 */
class ReviewRatingStatServiceTest {

	private ReviewRatingStatMapper statMapper;
	private ReviewBiteAverageCache cache;
	private ReviewRatingStatService service;

	@BeforeEach
	void setUp() {
		statMapper = mock(ReviewRatingStatMapper.class);
		cache = new ReviewBiteAverageCache();
		service = new ReviewRatingStatService(statMapper, cache);
	}

	@Test
	@DisplayName("평균·차이는 소수 2자리이고 분포는 8칸이다 (AC-MYP-011-02)")
	void stats() {
		cache.update(new BigDecimal("3.840"));
		when(statMapper.findMyRatingCounts(7L)).thenReturn(List.of(new ReviewRatingCountRow(new BigDecimal("3.5"), 1),
			new ReviewRatingCountRow(new BigDecimal("3.9"), 1), new ReviewRatingCountRow(new BigDecimal("5.0"), 1),
			new ReviewRatingCountRow(new BigDecimal("1.5"), 2)));

		ReviewRatingStats stats = service.find(7L);

		assertThat(stats.myAvg()).hasToString("3.08");
		assertThat(stats.biteAvg()).hasToString("3.84");
		assertThat(stats.diff()).hasToString("-0.76");
		assertThat(stats.distribution()).hasSize(8);
		assertThat(stats.distribution()).extracting(ReviewRatingStats.Bucket::count)
			.containsExactly(0, 2, 0, 0, 0, 2, 0, 1);
		assertThat(stats.distribution().get(7).to()).hasToString("5.0");
		assertThat(stats.reviewCount()).isEqualTo(5);
		assertThat(stats.calculatedAt()).isNotNull();
		assertThat(stats.calculatedAt().getOffset()).hasToString("+09:00");
	}

	@Test
	@DisplayName("내 리뷰가 없으면 내 값은 null·0 이고 8칸이 모두 0 이다 (AC-MYP-011-04)")
	void noStat() {
		ReviewRatingStats stats = service.find(7L);

		assertThat(stats.myAvg()).isNull();
		assertThat(stats.biteAvg()).isNull();
		assertThat(stats.diff()).isNull();
		assertThat(stats.reviewCount()).isZero();
		assertThat(stats.calculatedAt()).isNull();
		assertThat(stats.distribution()).hasSize(8).allMatch(bucket -> bucket.count() == 0);
	}

	@Test
	@DisplayName("캐시가 비었으면 한 번만 다시 계산해 채운다(서버 재시작 직후)")
	void reloadsEmptyCache() {
		when(statMapper.findAverageRating()).thenReturn(new BigDecimal("3.84000"));

		assertThat(service.find(7L).biteAvg()).hasToString("3.84");
		assertThat(service.find(7L).biteAvg()).hasToString("3.84");
		verify(statMapper, times(1)).findAverageRating();
	}
}
