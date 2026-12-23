package com.suseong01.bite.domain.admin.service;

import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.admin.dto.AdminBatchJobInsertRow;
import com.suseong01.bite.domain.admin.dto.AdminBatchJobName;
import com.suseong01.bite.domain.admin.dto.AdminBatchJobStart;
import com.suseong01.bite.domain.admin.dto.AdminBatchJobStatus;
import com.suseong01.bite.domain.admin.dto.AdminBatchTrigger;
import com.suseong01.bite.domain.admin.exception.AdminErrorCode;
import com.suseong01.bite.domain.common.facade.CommonFacade;
import com.suseong01.bite.domain.store.dto.StoreSyncResult;
import com.suseong01.bite.domain.store.facade.StoreFacade;
import com.suseong01.bite.domain.admin.mapper.AdminBatchJobMapper;
import com.suseong01.bite.global.exception.BusinessException;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * 가게 동기화(STORE_SYNC) 배치의 시작·실행·이력 기록. FUNC-STORE-001 1·2·8단계, FUNC-ADMIN-005
 * 실제 동기화는 {@link StoreFacade#syncStores}가 하고, 여기서는 중복 방지와 batch_job_history 기록만 맡는다.
 * 한 서버 인스턴스만 돈다는 전제로 {@link #start}를 직렬화해 RUNNING 확인과 생성 사이의 경쟁을 막는다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminStoreSyncBatchService {

	private static final String JOB_NAME = AdminBatchJobName.STORE_SYNC.name();
	private static final String STALE_MESSAGE = "시간 초과";
	private static final int MESSAGE_MAX_LENGTH = 500;

	private final AdminBatchJobMapper adminBatchJobMapper;
	private final StoreFacade storeFacade;
	private final CommonFacade commonFacade;
	private final AdminBatchProperties properties;

	/**
	 * RUNNING 이력을 만들고 시작 정보를 돌려준다. 오래된 RUNNING 은 먼저 FAILED 로 정리한다.
	 * 이미 RUNNING 이면 수동 실행(ADMIN)은 BATCH_RUNNING 으로 거절하고, 스케줄 실행은 빈 값(건너뜀)이다.
	 */
	public synchronized Optional<AdminBatchJobStart> start(AdminBatchTrigger trigger) {
		LocalDateTime now = LocalDateTime.now();
		adminBatchJobMapper.failStaleRunning(JOB_NAME, now.minus(properties.staleRunningTimeout()), now,
			STALE_MESSAGE);

		if (adminBatchJobMapper.existsRunning(JOB_NAME)) {
			if (trigger == AdminBatchTrigger.ADMIN) {
				throw new BusinessException(AdminErrorCode.BATCH_RUNNING);
			}
			log.info("가게 동기화가 이미 실행 중이라 이번 스케줄 실행은 건너뜁니다");
			return Optional.empty();
		}

		AdminBatchJobInsertRow row = new AdminBatchJobInsertRow(JOB_NAME, trigger.name(), now);
		adminBatchJobMapper.insertRunning(row);
		return Optional.of(new AdminBatchJobStart(row.getId(), AdminBatchJobName.STORE_SYNC, now));
	}

	/**
	 * 시작한 이력에 대해 동기화를 실행하고 결과를 기록한다. 예외는 밖으로 던지지 않고 FAILED 로 남긴다.
	 * 성공이면 true 를 돌려주고, 스케줄러는 이때만 다음 단계(리뷰어 가중치·가게 평점)를 이어서 실행한다.
	 * 변경분 기준은 마지막 SUCCESS 의 시작 시각이다(실행 중 바뀐 건이 다음 회차에 다시 잡히도록).
	 * 성공 이력이 없으면 store 의 원본 갱신 시각 최댓값을 쓴다.
	 */
	public boolean execute(AdminBatchJobStart start) {
		try {
			commonFacade.refreshMasterData();
			LocalDateTime lastSuccessAt = findLastSuccessAt(start);
			StoreSyncResult result = storeFacade.syncStores(lastSuccessAt);
			finish(start.jobId(), AdminBatchJobStatus.SUCCESS, result.processed(), result.failed(), summary(result));
			return true;
		} catch (Exception e) {
			// 예외 메시지에는 요청 URL 등이 섞일 수 있어 로그·이력에 클래스 이름과 에러 코드만 남긴다
			String reason = reasonOf(e);
			log.error("가게 동기화 실패 jobId={} reason={}", start.jobId(), reason);
			finish(start.jobId(), AdminBatchJobStatus.FAILED, 0, 0, "동기화 실패: " + reason);
			return false;
		}
	}

	/** 실행 요청을 받지 못해 시작한 이력을 실패로 닫는다 */
	public void fail(AdminBatchJobStart start, String message) {
		finish(start.jobId(), AdminBatchJobStatus.FAILED, 0, 0, message);
	}

	/**
	 * 변경분 기준 시각. 이번 실행의 RUNNING 행은 SUCCESS 가 아니므로 조회에 잡히지 않는다.
	 * 성공 이력이 없으면 이미 적재된 가게의 원본 갱신 시각 최댓값을 쓰고, 가게도 없으면 null(전체 수신)이다.
	 */
	private LocalDateTime findLastSuccessAt(AdminBatchJobStart start) {
		LocalDateTime lastSuccess = adminBatchJobMapper.findLastSuccessStartedAt(start.jobName().name());
		return lastSuccess != null ? lastSuccess : storeFacade.findLastSourceModifiedAt();
	}

	private void finish(Long jobId, AdminBatchJobStatus status, int processed, int failed, String message) {
		adminBatchJobMapper.finish(jobId, status.name(), LocalDateTime.now(), processed, failed,
			truncate(message));
	}

	private String summary(StoreSyncResult r) {
		return "신규 %d, 수정 %d, 폐업 %d, 건너뜀 %d".formatted(r.inserted(), r.updated(), r.closed(), r.skipped());
	}

	private String reasonOf(Exception e) {
		if (e instanceof BusinessException be) {
			return be.getErrorCode().getCode();
		}
		return e.getClass().getSimpleName();
	}

	private String truncate(String message) {
		return message.length() <= MESSAGE_MAX_LENGTH ? message : message.substring(0, MESSAGE_MAX_LENGTH);
	}
}
