package com.suseong01.bite.domain.admin.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.admin.dto.AdminBatchJobInsertRow;
import com.suseong01.bite.domain.admin.dto.AdminBatchJobName;
import com.suseong01.bite.domain.admin.dto.AdminBatchJobStart;
import com.suseong01.bite.domain.admin.dto.AdminBatchJobStatus;
import com.suseong01.bite.domain.admin.dto.AdminBatchTrigger;
import com.suseong01.bite.domain.admin.exception.AdminErrorCode;
import com.suseong01.bite.domain.admin.mapper.AdminBatchJobMapper;
import com.suseong01.bite.domain.ranking.dto.RankingBatchResult;
import com.suseong01.bite.domain.ranking.facade.RankingFacade;
import com.suseong01.bite.domain.review.dto.ReviewScoreBatchResult;
import com.suseong01.bite.domain.review.facade.ReviewFacade;
import com.suseong01.bite.global.exception.BusinessException;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * 리뷰어 가중치(REVIEWER_WEIGHT), 가게 평점(STORE_SCORE), 랭킹(RANKING), 특화 보정(SPECIALTY_CATEGORY) 배치의
 * 시작·실행·이력 기록.
 * FUNC-RANKING-001, FUNC-RANKING-002, FUNC-RANKING-006, FUNC-RANKING-007, FUNC-ADMIN-004
 * 실제 계산은 {@link ReviewFacade}·{@link RankingFacade}가 하고, 여기서는 중복 방지와 batch_job_history 기록만 맡는다.
 * 작업은 순서대로 이어서 실행하며, 앞 단계가 실패하면 뒤 단계는 시작하지 않는다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminScoreBatchService {

	/** 이어서 실행하는 순서 */
	private static final List<AdminBatchJobName> CHAIN = List.of(AdminBatchJobName.REVIEWER_WEIGHT,
		AdminBatchJobName.STORE_SCORE, AdminBatchJobName.RANKING);
	private static final String STALE_MESSAGE = "시간 초과";
	private static final int MESSAGE_MAX_LENGTH = 500;

	private final AdminBatchJobMapper adminBatchJobMapper;
	private final ReviewFacade reviewFacade;
	private final RankingFacade rankingFacade;
	private final AdminBatchProperties properties;

	/**
	 * 가게 동기화 성공 뒤 REVIEWER_WEIGHT → STORE_SCORE → RANKING 을 차례로 실행한다.
	 * 실행 범위의 작업 중 RUNNING 이 있으면 건너뛰고, 한 단계가 FAILED 면 뒤 단계는 시작하지 않는다.
	 *
	 * @return 세 단계가 모두 성공하면 true
	 */
	public boolean runChain(AdminBatchTrigger trigger) {
		for (AdminBatchJobName jobName : CHAIN) {
			Optional<AdminBatchJobStart> start = start(jobName, trigger);
			if (start.isEmpty() || !execute(start.get())) {
				return false;
			}
		}
		return true;
	}

	/**
	 * 특화 카테고리 2차 보정. 예약 실행의 마지막 단계라 CHAIN 에 넣지 않는다(수동 실행에 따라붙지 않게). FUNC-COMMON-002
	 * 실패하면 이 작업만 FAILED 이고 앞서 끝난 평점·랭킹은 그대로다.
	 */
	public void runSpecialtyCategory() {
		start(AdminBatchJobName.SPECIALTY_CATEGORY, AdminBatchTrigger.SCHEDULER).ifPresent(this::execute);
	}

	/** RUNNING 이력을 만든다. 오래된 RUNNING 은 먼저 FAILED 로 정리하고, 이미 RUNNING 이면 건너뛴다(빈 값) */
	synchronized Optional<AdminBatchJobStart> start(AdminBatchJobName jobName, AdminBatchTrigger trigger) {
		LocalDateTime now = LocalDateTime.now();
		adminBatchJobMapper.failStaleRunning(jobName.name(), now.minus(properties.staleRunningTimeout()), now,
			STALE_MESSAGE);

		if (adminBatchJobMapper.existsRunning(jobName.name())) {
			if (trigger == AdminBatchTrigger.ADMIN) {
				throw new BusinessException(AdminErrorCode.BATCH_RUNNING);
			}
			log.info("{} 가 이미 실행 중이라 이번 스케줄 실행은 건너뜁니다", jobName);
			return Optional.empty();
		}

		AdminBatchJobInsertRow row = new AdminBatchJobInsertRow(jobName.name(), trigger.name(), now);
		adminBatchJobMapper.insertRunning(row);
		return Optional.of(new AdminBatchJobStart(row.getId(), jobName, now));
	}

	/**
	 * 시작한 이력에 대해 계산을 실행하고 결과를 기록한다. 예외는 밖으로 던지지 않고 FAILED 로 남긴다.
	 *
	 * @return 성공이면 true
	 */
	boolean execute(AdminBatchJobStart start) {
		return execute(start, () -> switch (start.jobName()) {
			case REVIEWER_WEIGHT -> JobOutcome.of(reviewFacade.runReviewerWeight());
			case STORE_SCORE -> JobOutcome.of(reviewFacade.runStoreScore());
			case RANKING -> JobOutcome.of(rankingFacade.runRanking());
			case SPECIALTY_CATEGORY -> JobOutcome.of(reviewFacade.runSpecialtyCategory());
			default -> throw new IllegalArgumentException("지원하지 않는 작업: " + start.jobName());
		});
	}

	/** 시작한 이력에 대해 job 을 실행하고 성공·실패를 기록한다 */
	boolean execute(AdminBatchJobStart start, Supplier<JobOutcome> job) {
		try {
			JobOutcome outcome = job.get();
			finish(start.jobId(), AdminBatchJobStatus.SUCCESS, outcome.processedCount(), outcome.summary());
			return true;
		} catch (Exception e) {
			String reason = e instanceof BusinessException be ? be.getErrorCode().getCode()
				: e.getClass().getSimpleName();
			log.error("{} 실패 jobId={} reason={}", start.jobName(), start.jobId(), reason);
			finish(start.jobId(), AdminBatchJobStatus.FAILED, 0, "계산 실패: " + reason);
			return false;
		}
	}

	private void finish(Long jobId, AdminBatchJobStatus status, int processed, String message) {
		String truncated = message.length() <= MESSAGE_MAX_LENGTH ? message : message.substring(0, MESSAGE_MAX_LENGTH);
		adminBatchJobMapper.finish(jobId, status.name(), LocalDateTime.now(), processed, 0, truncated);
	}

	/** 도메인마다 다른 결과 타입을 이력 기록에 필요한 값만 남겨 하나로 맞춘다 */
	record JobOutcome(int processedCount, String summary) {

		static JobOutcome of(ReviewScoreBatchResult result) {
			return new JobOutcome(result.processedCount(), result.summary());
		}

		static JobOutcome of(RankingBatchResult result) {
			return new JobOutcome(result.processedCount(), result.summary());
		}
	}
}
