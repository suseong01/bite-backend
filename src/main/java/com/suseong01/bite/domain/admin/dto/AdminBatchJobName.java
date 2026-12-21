package com.suseong01.bite.domain.admin.dto;

/**
 * batch_job_history.job_name 값. 수동 실행은 STORE_SYNC 만 지원하고 나머지는 해당 배치 구현 이슈에서 추가한다.
 * RANKING, BITE100 등은 해당 배치 구현 이슈에서 추가한다.
 * FUNC-ADMIN-004, FUNC-ADMIN-005, FUNC-RANKING-006, FUNC-RANKING-007
 */
public enum AdminBatchJobName {

	STORE_SYNC,
	/** 리뷰어 가중치 산정(FUNC-RANKING-006). 스케줄러가 가게 동기화 뒤에 실행한다 */
	REVIEWER_WEIGHT,
	/** 가게 가중 평점 계산(FUNC-RANKING-007). 리뷰어 가중치 산정 뒤에 실행한다 */
	STORE_SCORE

}
