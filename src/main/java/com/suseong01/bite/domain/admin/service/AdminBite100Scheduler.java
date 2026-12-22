package com.suseong01.bite.domain.admin.service;

import java.time.LocalDate;
import java.time.ZoneId;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.suseong01.bite.domain.admin.dto.AdminBatchTrigger;

import lombok.RequiredArgsConstructor;

/**
 * 매년 정해진 날 직전 연도의 BITE 100 을 선정한다(기본 1월 2일 04:00 KST). FUNC-AWARD-001
 */
@Component
@RequiredArgsConstructor
public class AdminBite100Scheduler {

	private static final ZoneId KST = ZoneId.of("Asia/Seoul");

	private final AdminBite100BatchService batchService;

	@Scheduled(cron = "${bite100.schedule:0 0 4 2 1 *}", zone = "Asia/Seoul")
	public void run() {
		int year = LocalDate.now(KST).getYear() - 1;
		batchService.start(AdminBatchTrigger.SCHEDULER).ifPresent(start -> batchService.execute(start, year));
	}
}
