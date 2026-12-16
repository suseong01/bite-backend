package com.suseong01.bite.domain.admin.mapper;

import java.time.LocalDateTime;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.suseong01.bite.domain.admin.dto.AdminBatchJobInsertRow;

/**
 * batch_job_history 테이블 접근. FUNC-STORE-001, FUNC-ADMIN-004, FUNC-ADMIN-005
 */
@Mapper
public interface AdminBatchJobMapper {

	/** RUNNING 행을 만든다. 생성된 id 는 row 에 채워진다 */
	void insertRunning(AdminBatchJobInsertRow row);

	/** 해당 작업이 RUNNING 인 행이 있으면 true */
	boolean existsRunning(@Param("jobName") String jobName);

	/** 시작이 threshold 보다 오래된 RUNNING 행을 FAILED 로 바꾼다. 바뀐 행 수를 돌려준다 */
	int failStaleRunning(@Param("jobName") String jobName, @Param("threshold") LocalDateTime threshold,
		@Param("finishedAt") LocalDateTime finishedAt, @Param("message") String message);

	/** RUNNING 행을 SUCCESS/FAILED 로 끝낸다 */
	void finish(@Param("id") Long id, @Param("status") String status, @Param("finishedAt") LocalDateTime finishedAt,
		@Param("processedCnt") int processedCnt, @Param("failedCnt") int failedCnt,
		@Param("message") String message);

	/** 마지막 SUCCESS 행의 시작 시각. 없으면 null */
	LocalDateTime findLastSuccessStartedAt(@Param("jobName") String jobName);

}
