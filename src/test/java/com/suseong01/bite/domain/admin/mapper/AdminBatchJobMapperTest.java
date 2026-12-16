package com.suseong01.bite.domain.admin.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;

import com.suseong01.bite.domain.admin.dto.AdminBatchJobInsertRow;

/**
 * batch_job_history 매퍼 SQL 확인. FUNC-STORE-001, FUNC-ADMIN-005
 * 실행 중인 MySQL이 필요하다. 테스트가 넣은 행은 롤백된다. 운영 DB 에 STORE_SYNC 이력이 이미 있을 수 있어
 * 전용 job_name(TEST_JOB)으로만 확인한다.
 */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class AdminBatchJobMapperTest {

	private static final String JOB = "TEST_JOB";
	private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 16, 2, 0);

	@Autowired
	private AdminBatchJobMapper mapper;

	@Autowired
	private JdbcTemplate jdbc;

	private Long insert(LocalDateTime startedAt) {
		AdminBatchJobInsertRow row = new AdminBatchJobInsertRow(JOB, "SCHEDULER", startedAt);
		mapper.insertRunning(row);
		return row.getId();
	}

	private Map<String, Object> find(Long id) {
		return jdbc.queryForMap("SELECT * FROM batch_job_history WHERE id = ?", id);
	}

	@Test
	@DisplayName("RUNNING 행이 생기고 id 가 채워지며 existsRunning 이 true 가 된다")
	void insertRunning() {
		assertThat(mapper.existsRunning(JOB)).isFalse();

		Long id = insert(NOW);

		assertThat(id).isNotNull();
		assertThat(find(id)).containsEntry("status", "RUNNING").containsEntry("triggered_by", "SCHEDULER");
		assertThat(mapper.existsRunning(JOB)).isTrue();
	}

	@Test
	@DisplayName("finish 는 결과를 기록하고, 이미 끝난 행은 다시 바꾸지 않는다")
	void finish() {
		Long id = insert(NOW);

		mapper.finish(id, "SUCCESS", NOW.plusMinutes(5), 10, 2, "요약");
		mapper.finish(id, "FAILED", NOW.plusMinutes(9), 0, 0, "덮어쓰기");

		Map<String, Object> row = find(id);
		assertThat(row).containsEntry("status", "SUCCESS").containsEntry("processed_cnt", 10)
			.containsEntry("failed_cnt", 2).containsEntry("message", "요약");
		assertThat(mapper.existsRunning(JOB)).isFalse();
	}

	@Test
	@DisplayName("threshold 보다 오래된 RUNNING 만 FAILED(시간 초과)로 바뀐다")
	void failStaleRunning() {
		Long old = insert(NOW.minusHours(4));
		Long fresh = insert(NOW.minusHours(2));

		int changed = mapper.failStaleRunning(JOB, NOW.minusHours(3), NOW, "시간 초과");

		assertThat(changed).isEqualTo(1);
		assertThat(find(old)).containsEntry("status", "FAILED").containsEntry("message", "시간 초과");
		assertThat(find(old).get("finished_at")).isNotNull();
		assertThat(find(fresh)).containsEntry("status", "RUNNING");
	}

	@Test
	@DisplayName("마지막 성공 시각은 SUCCESS 행의 started_at 이고, 없으면 null 이다")
	void findLastSuccessStartedAt() {
		assertThat(mapper.findLastSuccessStartedAt(JOB)).isNull();

		Long first = insert(NOW.minusDays(2));
		mapper.finish(first, "SUCCESS", NOW.minusDays(2).plusMinutes(3), 1, 0, null);
		Long second = insert(NOW.minusDays(1));
		mapper.finish(second, "SUCCESS", NOW.minusDays(1).plusMinutes(3), 1, 0, null);
		Long failed = insert(NOW.minusHours(5));
		mapper.finish(failed, "FAILED", NOW.minusHours(5), 0, 0, "x");
		insert(NOW.minusHours(1)); // RUNNING

		assertThat(mapper.findLastSuccessStartedAt(JOB)).isEqualTo(NOW.minusDays(1));
	}
}
