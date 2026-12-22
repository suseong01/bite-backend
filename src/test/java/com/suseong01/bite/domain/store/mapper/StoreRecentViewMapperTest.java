package com.suseong01.bite.domain.store.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;

import com.suseong01.bite.domain.store.dto.StoreRecentViewRow;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;

/**
 * 최근 본 가게 기록 매퍼 SQL 확인. FUNC-STORE-008, AC-STORE-008-05
 * 실행 중인 MySQL이 필요하다. MyBatis 계층만 띄우며(@MybatisTest), 테스트에서 넣은 데이터는 롤백된다.
 */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class StoreRecentViewMapperTest {

	private static final LocalDateTime BASE_TIME = LocalDateTime.of(2026, 12, 1, 12, 0, 0);
	private static final int KEEP = 20;

	@Autowired
	private StoreRecentViewMapper mapper;

	@Autowired
	private JdbcTemplate jdbc;

	private int categoryId;
	private int regionId;
	private long memberId;
	private int seq;

	@BeforeEach
	void setUp() {
		categoryId = (int) insertAndGetId("INSERT INTO category (name, kind) VALUES ('최근본테스트분야', 'BASE')");
		regionId = (int) insertAndGetId("INSERT INTO region (name, level) VALUES ('최근본테스트시도', 'SIDO')");
		memberId = newMember();
	}

	// ---------- 헬퍼 ----------

	private long insertAndGetId(String sql, Object... args) {
		GeneratedKeyHolder keyHolder = new GeneratedKeyHolder();
		jdbc.update(con -> {
			var ps = con.prepareStatement(sql, new String[] {"id"});
			for (int i = 0; i < args.length; i++) {
				ps.setObject(i + 1, args[i]);
			}
			return ps;
		}, keyHolder);
		return keyHolder.getKey().longValue();
	}

	private long newMember() {
		int n = ++seq;
		return insertAndGetId("INSERT INTO member (email, nickname) VALUES (?, ?)", "rv-" + n + "@test.local",
			"최근본회원" + n);
	}

	private long newStore() {
		int n = ++seq;
		return insertAndGetId("INSERT INTO store (source_key, name, category_id, region_id, status, synced_at) "
			+ "VALUES (?, ?, ?, ?, 'OPEN', NOW())", "RV-" + n, "최근본가게" + n, categoryId, regionId);
	}

	private void view(long member, long storeId, LocalDateTime viewedAt) {
		jdbc.update("INSERT INTO recent_view (member_id, store_id, viewed_at) VALUES (?, ?, ?)", member, storeId,
			Timestamp.valueOf(viewedAt));
	}

	private LocalDateTime viewedAt(long member, long storeId) {
		return jdbc.queryForObject("SELECT viewed_at FROM recent_view WHERE member_id = ? AND store_id = ?",
			LocalDateTime.class, member, storeId);
	}

	private List<Long> storeIdsNewestFirst(long member) {
		return jdbc.queryForList("SELECT store_id FROM recent_view WHERE member_id = ? "
			+ "ORDER BY viewed_at DESC, store_id DESC", Long.class, member);
	}

	// ---------- upsert ----------

	@Test
	@DisplayName("처음 보면 한 줄이 생긴다")
	void firstViewInserts() {
		long storeId = newStore();

		mapper.upsert(memberId, storeId);

		assertThat(mapper.countByMember(memberId)).isEqualTo(1);
		assertThat(viewedAt(memberId, storeId)).isNotNull();
	}

	@Test
	@DisplayName("같은 가게를 다시 보면 한 줄만 남고 본 시각이 갱신된다 (AC-008-05)")
	void sameStoreKeepsOneRowAndRefreshesTime() {
		long storeId = newStore();
		view(memberId, storeId, BASE_TIME);

		mapper.upsert(memberId, storeId);

		assertThat(mapper.countByMember(memberId)).isEqualTo(1);
		assertThat(viewedAt(memberId, storeId)).isAfter(BASE_TIME);
	}

	@Test
	@DisplayName("다시 본 가게가 맨 앞으로 온다 (AC-008-05)")
	void reviewedStoreMovesToFront() {
		long first = newStore();
		long second = newStore();
		view(memberId, first, BASE_TIME);
		view(memberId, second, BASE_TIME.plusMinutes(1));

		mapper.upsert(memberId, first);

		assertThat(storeIdsNewestFirst(memberId)).containsExactly(first, second);
	}

	@Test
	@DisplayName("다른 회원의 기록은 섞이지 않는다")
	void membersAreIndependent() {
		long other = newMember();
		long storeId = newStore();

		mapper.upsert(memberId, storeId);
		mapper.upsert(other, storeId);

		assertThat(mapper.countByMember(memberId)).isEqualTo(1);
		assertThat(mapper.countByMember(other)).isEqualTo(1);
	}

	// ---------- 20개 유지 ----------

	@Test
	@DisplayName("20개를 넘기면 가장 오래 전에 본 가게부터 지운다")
	void keepsLatest20() {
		long oldest = 0;
		for (int i = 0; i < 21; i++) {
			long storeId = newStore();
			if (i == 0) {
				oldest = storeId;
			}
			view(memberId, storeId, BASE_TIME.plusMinutes(i));
		}

		int deleted = mapper.deleteOlderThanLatest(memberId, 0L, KEEP);

		assertThat(deleted).isEqualTo(1);
		assertThat(mapper.countByMember(memberId)).isEqualTo(KEEP);
		assertThat(storeIdsNewestFirst(memberId)).doesNotContain(oldest);
	}

	@Test
	@DisplayName("20개 이하이면 아무것도 지우지 않는다")
	void doesNothingUnderLimit() {
		for (int i = 0; i < KEEP; i++) {
			view(memberId, newStore(), BASE_TIME.plusMinutes(i));
		}

		assertThat(mapper.deleteOlderThanLatest(memberId, 0L, KEEP)).isZero();
		assertThat(mapper.countByMember(memberId)).isEqualTo(KEEP);
	}

	@Test
	@DisplayName("본 시각이 모두 같아도 방금 본 가게는 지워지지 않는다")
	void justViewedStoreSurvivesTies() {
		// 다른 가게 20개가 같은 시각, 방금 본 가게의 store_id 가 가장 작아 store_id 만으로는 맨 뒤로 밀린다
		long justViewed = newStore();
		for (int i = 0; i < KEEP; i++) {
			view(memberId, newStore(), BASE_TIME);
		}
		view(memberId, justViewed, BASE_TIME);

		mapper.deleteOlderThanLatest(memberId, justViewed, KEEP);

		assertThat(mapper.countByMember(memberId)).isEqualTo(KEEP);
		assertThat(storeIdsNewestFirst(memberId)).contains(justViewed);
	}

	@Test
	@DisplayName("정리는 다른 회원의 기록을 지우지 않는다")
	void cleanupDoesNotTouchOtherMembers() {
		long other = newMember();
		for (int i = 0; i < 25; i++) {
			view(other, newStore(), BASE_TIME.plusMinutes(i));
		}
		for (int i = 0; i < 21; i++) {
			view(memberId, newStore(), BASE_TIME.plusMinutes(i));
		}

		mapper.deleteOlderThanLatest(memberId, 0L, KEEP);

		assertThat(mapper.countByMember(memberId)).isEqualTo(KEEP);
		assertThat(mapper.countByMember(other)).isEqualTo(25);
	}

	@Test
	@DisplayName("기록 없는 회원은 지울 것이 없다")
	void noRowsNoDeletes() {
		assertThat(mapper.deleteOlderThanLatest(memberId, 0L, KEEP)).isZero();
		assertThat(mapper.countByMember(memberId)).isZero();
	}

	// ---------- 조회 (FUNC-STORE-016) ----------

	@Test
	@DisplayName("내 기록만 최신순(같은 시각은 가게 ID 내림차순)으로 limit 개까지 읽는다")
	void findRecentNewestFirst() {
		long oldest = newStore();
		long tieLow = newStore();
		long tieHigh = newStore();
		view(memberId, oldest, BASE_TIME);
		view(memberId, tieLow, BASE_TIME.plusMinutes(1));
		view(memberId, tieHigh, BASE_TIME.plusMinutes(1));
		view(newMember(), newStore(), BASE_TIME.plusMinutes(2));

		assertThat(mapper.findRecent(memberId, 20))
			.extracting(StoreRecentViewRow::getStoreId)
			.containsExactly(tieHigh, tieLow, oldest);
		assertThat(mapper.findRecent(memberId, 2)).hasSize(2);
		assertThat(mapper.findRecent(memberId, 20).get(2).getViewedAt()).isEqualTo(BASE_TIME);
	}
}
