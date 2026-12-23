package com.suseong01.bite.domain.review.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.suseong01.bite.domain.review.dto.ReviewStoreScoreAggregateRow;
import com.suseong01.bite.domain.review.dto.ReviewStoreScoreUpsertRow;
import com.suseong01.bite.domain.review.mapper.ReviewScoreMapper;

import lombok.RequiredArgsConstructor;

/**
 * 리뷰를 쓰거나 고치거나 지운 직후 가게 평점을 다시 계산한다. FUNC-RANKING-007
 * 반영 리뷰가 min-weighted-review-count 미만인 가게만 단순 평균으로 바로 바꾼다. 그 이상은 가중치가 필요해 일일 배치가 맡는다.
 * 리뷰를 저장하는 트랜잭션 안에서만 부른다: 처음에 {@link #lock}, 저장이 끝난 뒤 {@link #refresh}.
 */
@Component
@RequiredArgsConstructor
@Transactional(propagation = Propagation.MANDATORY)
public class StoreScoreRefresher {

	private final ReviewScoreMapper mapper;
	private final ReviewScoreProperties props;

	/** 같은 가게에 동시에 쓴 리뷰가 서로를 못 보고 집계에서 빠지지 않게 가게 단위로 줄을 세운다 */
	public void lock(Long storeId) {
		mapper.lockStore(storeId);
	}

	public void refresh(Long storeId) {
		ReviewStoreScoreAggregateRow agg = mapper.findStoreScoreAggregate(storeId);
		if (agg == null) {
			mapper.deleteStoreScore(storeId);
			return;
		}
		if (agg.getReviewCount() >= props.minWeightedReviewCount()) {
			return;
		}
		mapper.upsertStoreScores(List.of(new ReviewStoreScoreUpsertRow(storeId, round3(agg.getRawAvg()),
			agg.getReviewCount(), agg.getReviewerCount(), round3(agg.getWeightSum()))),
			LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS));
	}

	private static BigDecimal round3(double v) {
		return BigDecimal.valueOf(v).setScale(3, RoundingMode.HALF_UP);
	}
}
