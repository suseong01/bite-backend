package com.suseong01.bite.domain.review.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.ZoneId;
import java.util.List;
import java.util.stream.IntStream;

import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.review.dto.ReviewMyStatRow;
import com.suseong01.bite.domain.review.dto.ReviewRatingStats;
import com.suseong01.bite.domain.review.mapper.ReviewRatingStatMapper;

import lombok.RequiredArgsConstructor;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * 내 평균 평점·별점 분포. 내 값은 일일 배치의 reviewer_stat, BITE 평균은 같은 배치가 채운 캐시를 읽는다(재시작으로 비었으면 다시 계산). FUNC-MYP-011
 */
@Service
@RequiredArgsConstructor
public class ReviewRatingStatService {

	private static final ZoneId KST = ZoneId.of("Asia/Seoul");
	private static final JsonMapper JSON = JsonMapper.builder().build();
	/** 구간의 시작·끝(별점 x10). ReviewerWeightCalculator 의 rating_dist 키와 같은 순서 */
	private static final int[][] BUCKETS = {
		{10, 14}, {15, 19}, {20, 24}, {25, 29}, {30, 34}, {35, 39}, {40, 44}, {45, 50}};

	private final ReviewRatingStatMapper mapMapper;
	private final ReviewBiteAverageCache biteAverageCache;

	public ReviewRatingStats find(Long memberId) {
		ReviewMyStatRow stat = mapMapper.findMyStat(memberId);
		BigDecimal myAvg = stat == null ? null : round(stat.getAvgRating());
		BigDecimal biteAvg = round(biteAverageCache.getOrLoad(mapMapper::findAverageRating));
		BigDecimal diff = myAvg == null || biteAvg == null ? null : myAvg.subtract(biteAvg);
		return new ReviewRatingStats(myAvg, biteAvg, diff, stat == null ? 0 : stat.getReviewCount(),
			distribution(stat), stat == null ? null : stat.getCalculatedAt().atZone(KST).toOffsetDateTime());
	}

	private List<ReviewRatingStats.Bucket> distribution(ReviewMyStatRow stat) {
		JsonNode counts = stat == null ? null : JSON.readTree(stat.getRatingDist());
		return IntStream.range(0, BUCKETS.length).mapToObj(i -> {
			BigDecimal from = BigDecimal.valueOf(BUCKETS[i][0], 1);
			BigDecimal to = BigDecimal.valueOf(BUCKETS[i][1], 1);
			int count = counts == null ? 0 : counts.path(from + "-" + to).asInt(0);
			return new ReviewRatingStats.Bucket(from, to, count);
		}).toList();
	}

	private BigDecimal round(BigDecimal value) {
		return value == null ? null : value.setScale(2, RoundingMode.HALF_UP);
	}
}
