package com.suseong01.bite.domain.ranking.facade;

import org.springframework.stereotype.Component;

import com.suseong01.bite.domain.ranking.dto.RankingBatchResult;
import com.suseong01.bite.domain.ranking.service.RankingService;

import lombok.RequiredArgsConstructor;

/**
 * 다른 도메인(admin 배치)이 쓰는 ranking 도메인의 공개 진입점.
 * 업무 규칙은 Service 에 있고 여기서는 전달만 한다. FUNC-RANKING-001, FUNC-RANKING-002
 * 배치 이력(batch_job_history) 기록과 실행 시점 결정은 호출하는 쪽이 한다.
 */
@Component
@RequiredArgsConstructor
public class RankingFacade {

	private final RankingService rankingService;

	/** 후보를 고르고 기준일의 랭킹·트렌드·트렌드 키워드를 산출해 저장한다. 실패하면 이번 실행의 변경은 되돌아간다 */
	public RankingBatchResult runRanking() {
		return rankingService.run();
	}
}
