package com.suseong01.bite.domain.admin.service;

import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.admin.dto.AdminBatchJobName;
import com.suseong01.bite.domain.admin.dto.AdminBatchJobStart;
import com.suseong01.bite.domain.admin.dto.AdminBatchJobStatus;
import com.suseong01.bite.domain.admin.dto.AdminBatchTrigger;
import com.suseong01.bite.domain.admin.mapper.AdminBatchJobMapper;
import com.suseong01.bite.domain.award.dto.AwardSelectionResult;
import com.suseong01.bite.domain.award.facade.AwardFacade;
import com.suseong01.bite.global.exception.BusinessException;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * BITE 100 선정(BITE100) 배치의 시작·실행·이력 기록. FUNC-AWARD-001, FUNC-ADMIN-004
 * 선정은 {@link AwardFacade}가 하고, 여기서는 batch_job_history 기록만 맡는다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminBite100BatchService {

	private static final int MESSAGE_MAX_LENGTH = 500;

	private final AdminScoreBatchService scoreBatchService;
	private final AdminBatchJobMapper adminBatchJobMapper;
	private final AwardFacade awardFacade;

	/** 그 연도의 선정 결과가 이미 있는지 */
	public boolean isSelected(int year) {
		return awardFacade.isSelected(year);
	}

	/** RUNNING 이력을 만든다. 이미 RUNNING 이면 ADMIN 은 BATCH_RUNNING, 스케줄러는 빈 값이다 */
	public Optional<AdminBatchJobStart> start(AdminBatchTrigger trigger) {
		return scoreBatchService.start(AdminBatchJobName.BITE100, trigger);
	}

	/** 선정을 실행하고 결과를 기록한다. 예외는 밖으로 던지지 않고 FAILED 로 남긴다 */
	public void execute(AdminBatchJobStart start, int year) {
		try {
			if (awardFacade.isSelected(year)) {
				finish(start, AdminBatchJobStatus.SUCCESS, 0, "이미 선정됨");
				return;
			}
			AwardSelectionResult result = awardFacade.select(year);
			if (result.rankingDate() == null) {
				finish(start, AdminBatchJobStatus.FAILED, 0, "랭킹 결과 없음");
				return;
			}
			finish(start, AdminBatchJobStatus.SUCCESS, result.selectedCount(),
				"%d년 선정, 기준일 %s".formatted(year, result.rankingDate()));
		} catch (Exception e) {
			String reason = e instanceof BusinessException be ? be.getErrorCode().getCode()
				: e.getClass().getSimpleName();
			log.error("BITE100 실패 jobId={} reason={}", start.jobId(), reason);
			finish(start, AdminBatchJobStatus.FAILED, 0, "선정 실패: " + reason);
		}
	}

	/** 실행 요청을 받지 못해 시작한 이력을 실패로 닫는다 */
	public void fail(AdminBatchJobStart start, String message) {
		finish(start, AdminBatchJobStatus.FAILED, 0, message);
	}

	private void finish(AdminBatchJobStart start, AdminBatchJobStatus status, int processed, String message) {
		String truncated = message.length() <= MESSAGE_MAX_LENGTH ? message : message.substring(0, MESSAGE_MAX_LENGTH);
		adminBatchJobMapper.finish(start.jobId(), status.name(), LocalDateTime.now(), processed, 0, truncated);
	}
}
