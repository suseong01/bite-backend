package com.suseong01.bite.domain.admin.dto;

import java.time.LocalDateTime;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;

/**
 * RUNNING 이력 INSERT 용 매핑 객체. INSERT 뒤 생성된 id 가 채워진다. FUNC-ADMIN-005
 */
@Getter
@RequiredArgsConstructor
public class AdminBatchJobInsertRow {

	private final String jobName;
	private final String triggeredBy;
	private final LocalDateTime startedAt;

	@Setter
	private Long id;

}
