package com.suseong01.bite.domain.admin.controller;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.suseong01.bite.domain.admin.dto.AdminBatchJobRunRequest;
import com.suseong01.bite.domain.admin.dto.AdminBatchJobRunResponse;
import com.suseong01.bite.domain.admin.service.AdminBatchJobService;
import com.suseong01.bite.global.response.ApiResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * 배치 수동 실행 API. API-ADMIN-001 (관리자 권한은 SecurityConfig 의 /api/admin/** 규칙)
 */
@Tag(name = "Admin")
@RestController
@RequestMapping("/api/admin/batch-jobs")
@RequiredArgsConstructor
public class AdminBatchJobController {

	private final AdminBatchJobService adminBatchJobService;

	/** API-ADMIN-001 */
	@Operation(summary = "배치 수동 실행",
		description = "작업의 RUNNING 이력을 남기고 바로 응답한 뒤 비동기로 실행한다. 현재는 jobName=STORE_SYNC만 지원한다.")
	@PostMapping
	public ApiResponse<AdminBatchJobRunResponse> run(@RequestBody AdminBatchJobRunRequest request) {
		return ApiResponse.ok(adminBatchJobService.run(request));
	}
}
