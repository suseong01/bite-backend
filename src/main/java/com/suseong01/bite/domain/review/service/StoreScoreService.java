package com.suseong01.bite.domain.review.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.suseong01.bite.domain.review.dto.ReviewScoreBatchResult;
import com.suseong01.bite.domain.review.dto.ReviewStoreScoreAggregateRow;
import com.suseong01.bite.domain.review.dto.ReviewStoreScoreUpsertRow;
import com.suseong01.bite.domain.review.mapper.ReviewScoreMapper;

import lombok.RequiredArgsConstructor;

/**
 * 가게 가중 평점 계산 배치. FUNC-RANKING-007
 * 반영 리뷰가 min-weighted-review-count 이상이면 베이지안 가중 평점, 미만이면 별점의 단순 평균을 점수로 저장한다.
 * 가게 단순 평균·별점 분포는 따로 저장하지 않는다. 원본 review 는 바꾸지 않는다.
 */
@Service
@RequiredArgsConstructor
public class StoreScoreService {

	private static final int CHUNK_SIZE = 500;

	private final ReviewScoreMapper mapper;
	private final ReviewScoreProperties props;

	@Transactional
	public ReviewScoreBatchResult run() {
		LocalDateTime runAt = LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS);

		Double mu = mapper.findCountedReviewAverage();
		List<ReviewStoreScoreUpsertRow> rows = new ArrayList<>();
		if (mu != null) {
			for (ReviewStoreScoreAggregateRow agg : mapper.findStoreScoreAggregates()) {
				rows.add(new ReviewStoreScoreUpsertRow(agg.getStoreId(), round3(score(agg, mu)), agg.getReviewCount(),
					agg.getReviewerCount(), round3(agg.getWeightSum())));
			}
		}
		for (int from = 0; from < rows.size(); from += CHUNK_SIZE) {
			mapper.upsertStoreScores(rows.subList(from, Math.min(rows.size(), from + CHUNK_SIZE)), runAt);
		}
		mapper.deleteStaleStoreScores(runAt);
		return new ReviewScoreBatchResult(rows.size(), "가게 %d곳".formatted(rows.size()));
	}

	/** 5건 이상이면 (C×μg + Σ(weight×adjusted)) / (C + Σweight), 미만이면 가중하지 않은 별점 평균 */
	double score(ReviewStoreScoreAggregateRow agg, double mu) {
		if (agg.getReviewCount() < props.minWeightedReviewCount()) {
			return agg.getRawAvg();
		}
		double c = props.priorWeight();
		return (c * mu + agg.getWeightedSum()) / (c + agg.getWeightSum());
	}

	private static BigDecimal round3(double v) {
		return BigDecimal.valueOf(v).setScale(3, RoundingMode.HALF_UP);
	}
}
