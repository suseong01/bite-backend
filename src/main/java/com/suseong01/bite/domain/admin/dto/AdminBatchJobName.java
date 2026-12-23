package com.suseong01.bite.domain.admin.dto;

/**
 * batch_job_history.job_name 값. 수동 실행은 STORE_SYNC·BITE100 을 지원하고 나머지는 해당 배치 구현 이슈에서 추가한다.
 * FUNC-ADMIN-004, FUNC-ADMIN-005, FUNC-RANKING-001, FUNC-RANKING-002, FUNC-RANKING-006, FUNC-RANKING-007
 */
public enum AdminBatchJobName {

	STORE_SYNC,
	/** 리뷰어 가중치 산정(FUNC-RANKING-006). 스케줄러가 가게 동기화 뒤에 실행한다 */
	REVIEWER_WEIGHT,
	/** 가게 가중 평점 계산(FUNC-RANKING-007). 리뷰어 가중치 산정 뒤에 실행한다 */
	STORE_SCORE,
	/** 랭킹 후보 선정·랭킹 산출(FUNC-RANKING-001, FUNC-RANKING-002). 가게 평점 계산 뒤에 실행한다 */
	RANKING,
	/** 특화 카테고리 리뷰 다수결 보정(FUNC-COMMON-002). 예약 실행에서 랭킹 산출 뒤에만 실행한다 */
	SPECIALTY_CATEGORY,
	/** 특화 카테고리 일괄 분류(FUNC-COMMON-002). 운영자가 서버 실행 옵션으로 돌리는 1회성 작업 */
	SPECIALTY_BACKFILL,
	/** 미연결 사진 정리(FUNC-REVIEW-002). 예약 실행의 마지막에 스케줄러만 실행한다 */
	PHOTO_CLEANUP,
	/** BITE 100 선정(FUNC-AWARD-001). 매년 정해진 날 스케줄러가 실행하고 관리자도 수동 실행한다 */
	BITE100

}
