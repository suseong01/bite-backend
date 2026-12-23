package com.suseong01.bite.domain.review.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.List;

import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.review.dto.ReviewRatingCountRow;
import com.suseong01.bite.domain.review.dto.ReviewRatingStats;
import com.suseong01.bite.domain.review.mapper.ReviewRatingStatMapper;

import lombok.RequiredArgsConstructor;

/**
 * 내 평균 평점·별점 분포. 내 값은 조회할 때 review 에서 바로 계산하고, BITE 평균은 일일 배치가 채운 캐시를 읽는다
 * (재시작으로 비었으면 다시 계산). FUNC-MYP-011
 */
@Service
@RequiredArgsConstructor
public class ReviewRatingStatService {

	private static final ZoneId KST = ZoneId.of("Asia/Seoul");
	/** 구간의 시작·끝(별점 x10). ReviewerWeightCalculator 의 rating_dist 키와 같은 순서 */
	private static final int[][] BUCKETS = {
		{10, 14}, {15, 19}, {20, 24}, {25, 29}, {30, 34}, {35, 39}, {40, 44}, {45, 50}};

	private final ReviewRatingStatMapper statMapper;
	private final ReviewBiteAverageCache biteAverageCache;

	public ReviewRatingStats find(Long memberId) {
		List<ReviewRatingCountRow> counts = statMapper.findMyRatingCounts(memberId);
		int reviewCount = counts.stream().mapToInt(ReviewRatingCountRow::getReviewCount).sum();
		BigDecimal myAvg = reviewCount == 0 ? null : average(counts, reviewCount);
		BigDecimal biteAvg = round(biteAverageCache.getOrLoad(statMapper::findAverageRating));
		BigDecimal diff = myAvg == null || biteAvg == null ? null : myAvg.subtract(biteAvg);
		OffsetDateTime calculatedAt = reviewCount == 0 ? null : OffsetDateTime.now(KST).truncatedTo(ChronoUnit.SECONDS);
		return new ReviewRatingStats(myAvg, biteAvg, diff, reviewCount, distribution(counts), calculatedAt);
	}

	private BigDecimal average(List<ReviewRatingCountRow> counts, int reviewCount) {
		BigDecimal sum = counts.stream()
			.map(row -> row.getRating().multiply(BigDecimal.valueOf(row.getReviewCount())))
			.reduce(BigDecimal.ZERO, BigDecimal::add);
		return sum.divide(BigDecimal.valueOf(reviewCount), 2, RoundingMode.HALF_UP);
	}

	private List<ReviewRatingStats.Bucket> distribution(List<ReviewRatingCountRow> counts) {
		return Arrays.stream(BUCKETS).map(bucket -> {
			BigDecimal from = BigDecimal.valueOf(bucket[0], 1);
			BigDecimal to = BigDecimal.valueOf(bucket[1], 1);
			int count = counts.stream()
				.filter(row -> row.getRating().compareTo(from) >= 0 && row.getRating().compareTo(to) <= 0)
				.mapToInt(ReviewRatingCountRow::getReviewCount)
				.sum();
			return new ReviewRatingStats.Bucket(from, to, count);
		}).toList();
	}

	private BigDecimal round(BigDecimal value) {
		return value == null ? null : value.setScale(2, RoundingMode.HALF_UP);
	}
}
