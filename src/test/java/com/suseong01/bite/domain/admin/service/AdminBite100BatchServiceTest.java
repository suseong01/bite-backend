package com.suseong01.bite.domain.admin.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.suseong01.bite.domain.award.dto.AwardSelectionResult;
import com.suseong01.bite.domain.award.facade.AwardFacade;
import com.suseong01.bite.domain.ranking.facade.RankingFacade;
import com.suseong01.bite.domain.review.facade.ReviewFacade;

/**
 * BITE 100 선정 배치의 이력 기록과 예약 실행. FUNC-AWARD-001, AC-AWARD-001-05·07·08
 */
class AdminBite100BatchServiceTest {

	private final int lastYear = LocalDate.now(ZoneId.of("Asia/Seoul")).getYear() - 1;

	private FakeAdminBatchJobMapper mapper;
	private AwardFacade awardFacade;
	private AdminBite100Scheduler scheduler;

	@BeforeEach
	void setUp() {
		mapper = new FakeAdminBatchJobMapper();
		awardFacade = mock(AwardFacade.class);
		AdminScoreBatchService scoreService = new AdminScoreBatchService(mapper, mock(ReviewFacade.class),
			mock(RankingFacade.class), new AdminBatchProperties(Duration.ofHours(3)));
		scheduler = new AdminBite100Scheduler(new AdminBite100BatchService(scoreService, mapper, awardFacade));
	}

	@Test
	@DisplayName("예약 실행은 직전 연도를 선정하고 SCHEDULER 로 남긴다")
	void schedulesLastYear() {
		when(awardFacade.select(lastYear)).thenReturn(new AwardSelectionResult(LocalDate.of(2026, 12, 31), 300));

		scheduler.run();

		assertThat(mapper.jobs).singleElement().satisfies(job -> {
			assertThat(job.jobName).isEqualTo("BITE100");
			assertThat(job.triggeredBy).isEqualTo("SCHEDULER");
			assertThat(job.status).isEqualTo("SUCCESS");
			assertThat(job.processedCnt).isEqualTo(300);
			assertThat(job.message).contains("2026-12-31");
		});
	}

	@Test
	@DisplayName("이미 선정한 연도는 다시 선정하지 않고 0건 SUCCESS 로 남긴다")
	void skipsSelectedYear() {
		when(awardFacade.isSelected(lastYear)).thenReturn(true);

		scheduler.run();

		verify(awardFacade, never()).select(anyInt());
		assertThat(mapper.jobs.get(0).status).isEqualTo("SUCCESS");
		assertThat(mapper.jobs.get(0).processedCnt).isZero();
		assertThat(mapper.jobs.get(0).message).isEqualTo("이미 선정됨");
	}

	@Test
	@DisplayName("랭킹이 한 번도 없으면 FAILED")
	void failsWithoutRanking() {
		when(awardFacade.select(lastYear)).thenReturn(new AwardSelectionResult(null, 0));

		scheduler.run();

		assertThat(mapper.jobs.get(0).status).isEqualTo("FAILED");
		assertThat(mapper.jobs.get(0).message).isEqualTo("랭킹 결과 없음");
	}

	@Test
	@DisplayName("선정 중 예외는 FAILED 로 남는다")
	void failsOnException() {
		when(awardFacade.select(lastYear)).thenThrow(new IllegalStateException("저장 실패"));

		scheduler.run();

		assertThat(mapper.jobs.get(0).status).isEqualTo("FAILED");
		assertThat(mapper.jobs.get(0).message).isEqualTo("선정 실패: IllegalStateException");
	}

	@Test
	@DisplayName("BITE100 이 RUNNING 이면 예약 실행은 건너뛴다")
	void skipsWhileRunning() {
		mapper.addJob("BITE100", "RUNNING", LocalDateTime.now());

		scheduler.run();

		assertThat(mapper.jobs).hasSize(1);
		verify(awardFacade, never()).select(anyInt());
	}
}
