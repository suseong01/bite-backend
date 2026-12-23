package com.suseong01.bite.domain.review.service;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.suseong01.bite.domain.review.dto.ReviewFollowerCountRow;
import com.suseong01.bite.domain.review.dto.ReviewScoreBatchResult;
import com.suseong01.bite.domain.review.dto.ReviewScoreInputRow;
import com.suseong01.bite.domain.review.dto.ReviewerWeightResult;
import com.suseong01.bite.domain.review.mapper.ReviewScoreMapper;

import lombok.RequiredArgsConstructor;

/**
 * 리뷰어 가중치 산정 배치. FUNC-RANKING-006
 * 쓰기(reviewer_stat, reviewer_expertise, review_weight UPSERT와 오래된 행 정리)를 하나의 트랜잭션으로 묶는다.
 * 실패하면 전체 롤백되어 어제 계산 결과가 그대로 남는다. batch_job_history 기록은 admin 이 맡는다.
 */
@Service
@RequiredArgsConstructor
public class ReviewerWeightService {

	/** 한 번의 INSERT 에 넣는 최대 행 수 */
	private static final int CHUNK_SIZE = 500;

	private final ReviewScoreMapper mapper;
	private final ReviewerWeightCalculator calculator;
	private final ReviewBiteAverageCache biteAverageCache;

	@Transactional
	public ReviewScoreBatchResult run() {
		LocalDateTime runAt = LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS);

		List<ReviewScoreInputRow> reviews = mapper.findCountedReviews();
		Map<Long, Integer> followerCounts = new HashMap<>();
		for (ReviewFollowerCountRow row : mapper.findFollowerCounts()) {
			followerCounts.put(row.getMemberId(), row.getFollowerCount());
		}
		ReviewerWeightResult result = calculator.calculate(reviews, followerCounts);

		chunked(result.stats(), runAt, mapper::upsertReviewerStats);
		chunked(result.expertise(), runAt, mapper::upsertReviewerExpertise);
		chunked(result.weights(), runAt, mapper::upsertReviewWeights);
		mapper.deleteStaleReviewerStats(runAt);
		mapper.deleteStaleReviewerExpertise(runAt);
		mapper.deleteStaleReviewWeights(runAt);

		biteAverageCache.update(result.globalAverage());
		return new ReviewScoreBatchResult(result.weights().size(), "리뷰어 %d명, 리뷰 %d건"
			.formatted(result.stats().size(), result.weights().size()));
	}

	private <T> void chunked(List<T> rows, LocalDateTime runAt, BiConsumer<List<T>, LocalDateTime> upsert) {
		for (int from = 0; from < rows.size(); from += CHUNK_SIZE) {
			upsert.accept(rows.subList(from, Math.min(rows.size(), from + CHUNK_SIZE)), runAt);
		}
	}
}
