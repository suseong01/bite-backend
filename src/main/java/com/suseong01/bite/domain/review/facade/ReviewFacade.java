package com.suseong01.bite.domain.review.facade;

import org.springframework.stereotype.Component;

import com.suseong01.bite.domain.review.dto.ReviewScoreBatchResult;
import com.suseong01.bite.domain.review.service.ReviewerWeightService;
import com.suseong01.bite.domain.review.service.StoreScoreService;

import lombok.RequiredArgsConstructor;

/**
 * 다른 도메인(admin 배치)이 쓰는 review 도메인의 공개 진입점.
 * 업무 규칙은 Service 에 있고 여기서는 전달만 한다. FUNC-RANKING-006, FUNC-RANKING-007
 * 배치 이력(batch_job_history) 기록과 실행 시점 결정은 호출하는 쪽이 한다.
 */
@Component
@RequiredArgsConstructor
public class ReviewFacade {

	private final ReviewerWeightService reviewerWeightService;
	private final StoreScoreService storeScoreService;

	/** 리뷰어 통계·분야 전문도·리뷰 반영도를 다시 계산해 저장한다. 실패하면 이전 결과가 유지된다 */
	public ReviewScoreBatchResult runReviewerWeight() {
		return reviewerWeightService.run();
	}

	/** 리뷰 반영도(review_weight)로 가게 가중 평점을 다시 계산해 store_score 에 저장한다 */
	public ReviewScoreBatchResult runStoreScore() {
		return storeScoreService.run();
	}
}
