package com.suseong01.bite.domain.admin.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.suseong01.bite.domain.admin.service.AdminBatchJobService;
import com.suseong01.bite.domain.admin.service.AdminBatchProperties;
import com.suseong01.bite.domain.admin.service.AdminBite100BatchService;
import com.suseong01.bite.domain.admin.service.AdminScoreBatchService;
import com.suseong01.bite.domain.admin.service.AdminStoreSyncBatchService;
import com.suseong01.bite.domain.admin.service.FakeAdminBatchJobMapper;
import com.suseong01.bite.domain.award.dto.AwardSelectionResult;
import com.suseong01.bite.domain.award.facade.AwardFacade;
import com.suseong01.bite.domain.common.facade.CommonFacade;
import com.suseong01.bite.domain.ranking.facade.RankingFacade;
import com.suseong01.bite.domain.review.facade.ReviewFacade;
import com.suseong01.bite.domain.store.dto.StoreSyncResult;
import com.suseong01.bite.domain.store.facade.StoreFacade;
import com.suseong01.bite.global.exception.GlobalExceptionHandler;

/**
 * API-ADMIN-001 경로·응답 JSON·입력 검증·중복 실행. FUNC-ADMIN-004, FUNC-ADMIN-005, AC-ADMIN-004-03·05
 * 보안 필터 없이 컨트롤러만 확인한다(관리자 권한은 SecurityConfig 규칙).
 */
class AdminBatchJobControllerTest {

	private FakeAdminBatchJobMapper mapper;
	private StoreFacade storeFacade;
	private Executor executor;
	private MockMvc mockMvc;
	private Runnable queued;
	private AwardFacade awardFacade;
	private AdminBite100BatchService bite100Service;

	@BeforeEach
	void setUp() {
		mapper = new FakeAdminBatchJobMapper();
		storeFacade = mock(StoreFacade.class);
		when(storeFacade.syncStores(any())).thenReturn(StoreSyncResult.empty());
		AdminStoreSyncBatchService batchService = new AdminStoreSyncBatchService(mapper, storeFacade,
			mock(CommonFacade.class), new AdminBatchProperties(Duration.ofHours(3)));
		// 요청 스레드에서 돌리지 않고 담아 두어, 응답 시점에는 RUNNING 임을 확인한다
		executor = r -> queued = r;
		awardFacade = mock(AwardFacade.class);
		AdminScoreBatchService scoreService = new AdminScoreBatchService(mapper, mock(ReviewFacade.class),
			mock(RankingFacade.class), new AdminBatchProperties(Duration.ofHours(3)));
		bite100Service = new AdminBite100BatchService(scoreService, mapper, awardFacade);
		mockMvc = MockMvcBuilders.standaloneSetup(new AdminBatchJobController(new AdminBatchJobService(batchService,
				bite100Service, executor)))
			.setControllerAdvice(new GlobalExceptionHandler())
			.build();
	}

	private org.springframework.test.web.servlet.ResultActions run(String body) throws Exception {
		return mockMvc.perform(post("/api/admin/batch-jobs").contentType(MediaType.APPLICATION_JSON).content(body));
	}

	@Test
	@DisplayName("STORE_SYNC 실행은 RUNNING 으로 바로 응답하고, 이후 비동기로 SUCCESS 가 된다")
	void runStoreSync() throws Exception {
		run("{\"jobName\":\"STORE_SYNC\"}")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.success").value(true))
			.andExpect(jsonPath("$.data.jobId").value(1))
			.andExpect(jsonPath("$.data.jobName").value("STORE_SYNC"))
			.andExpect(jsonPath("$.data.status").value("RUNNING"))
			.andExpect(jsonPath("$.data.chain[0]").value("STORE_SYNC"))
			.andExpect(jsonPath("$.data.startedAt").value(org.hamcrest.Matchers.endsWith("+09:00")));
		assertThat(mapper.jobs.get(0).status).isEqualTo("RUNNING");
		assertThat(mapper.jobs.get(0).triggeredBy).isEqualTo("ADMIN");

		queued.run();

		assertThat(mapper.jobs.get(0).status).isEqualTo("SUCCESS");
	}

	@Test
	@DisplayName("이미 RUNNING 이면 409 BATCH_RUNNING")
	void runWhileRunning() throws Exception {
		run("{\"jobName\":\"STORE_SYNC\"}").andExpect(status().isOk());

		run("{\"jobName\":\"STORE_SYNC\"}")
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("BATCH_RUNNING"));
		assertThat(mapper.jobs).hasSize(1);
	}

	@Test
	@DisplayName("jobName 누락·허용 값 아님·year 전송은 400 INVALID_INPUT 이고 이력이 생기지 않는다")
	void invalidInput() throws Exception {
		for (String body : new String[] {"{}", "{\"jobName\":\"UNKNOWN\"}", "{\"jobName\":\"RANKING\"}",
			"{\"jobName\":\"STORE_SYNC\",\"year\":2026}"}) {
			run(body).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_INPUT"));
		}
		assertThat(mapper.jobs).isEmpty();
	}

	@Test
	@DisplayName("BITE100 실행은 RUNNING 으로 바로 응답하고 이후 비동기로 선정한다")
	void runBite100() throws Exception {
		int year = currentYear() - 1;
		when(awardFacade.select(year)).thenReturn(new AwardSelectionResult(LocalDate.of(2026, 12, 22), 7));

		run("{\"jobName\":\"BITE100\",\"year\":" + year + "}")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.jobName").value("BITE100"))
			.andExpect(jsonPath("$.data.status").value("RUNNING"))
			.andExpect(jsonPath("$.data.chain[0]").value("BITE100"));
		queued.run();

		assertThat(mapper.jobs.get(0).status).isEqualTo("SUCCESS");
		assertThat(mapper.jobs.get(0).processedCnt).isEqualTo(7);
	}

	@Test
	@DisplayName("이미 선정한 연도는 409 BITE100_ALREADY_SELECTED 이고 이력이 생기지 않는다")
	void bite100AlreadySelected() throws Exception {
		when(awardFacade.isSelected(currentYear())).thenReturn(true);

		run("{\"jobName\":\"BITE100\",\"year\":" + currentYear() + "}")
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("BITE100_ALREADY_SELECTED"));
		assertThat(mapper.jobs).isEmpty();
	}

	@Test
	@DisplayName("BITE100 이 RUNNING 이면 409 BATCH_RUNNING")
	void bite100WhileRunning() throws Exception {
		String body = "{\"jobName\":\"BITE100\",\"year\":" + currentYear() + "}";
		run(body).andExpect(status().isOk());

		run(body).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("BATCH_RUNNING"));
		assertThat(mapper.jobs).hasSize(1);
	}

	@Test
	@DisplayName("BITE100 은 year 가 없거나 올해·작년이 아니면 400 INVALID_INPUT")
	void bite100InvalidYear() throws Exception {
		for (String body : new String[] {"{\"jobName\":\"BITE100\"}",
			"{\"jobName\":\"BITE100\",\"year\":" + (currentYear() - 2) + "}",
			"{\"jobName\":\"BITE100\",\"year\":" + (currentYear() + 1) + "}"}) {
			run(body).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_INPUT"));
		}
		assertThat(mapper.jobs).isEmpty();
	}

	private int currentYear() {
		return LocalDate.now(ZoneId.of("Asia/Seoul")).getYear();
	}

	@Test
	@DisplayName("실행기가 거절하면 이력은 FAILED 로 닫히고 503 을 돌려준다")
	void executorRejected() throws Exception {
		Executor rejecting = r -> {
			throw new RejectedExecutionException();
		};
		AdminStoreSyncBatchService batchService = new AdminStoreSyncBatchService(mapper, storeFacade,
			mock(CommonFacade.class), new AdminBatchProperties(Duration.ofHours(3)));
		MockMvc rejectingMvc = MockMvcBuilders.standaloneSetup(
				new AdminBatchJobController(new AdminBatchJobService(batchService, bite100Service, rejecting)))
			.setControllerAdvice(new GlobalExceptionHandler())
			.build();

		rejectingMvc.perform(post("/api/admin/batch-jobs").contentType(MediaType.APPLICATION_JSON)
				.content("{\"jobName\":\"STORE_SYNC\"}"))
			.andExpect(status().isServiceUnavailable());
		assertThat(mapper.jobs.get(0).status).isEqualTo("FAILED");
	}
}
