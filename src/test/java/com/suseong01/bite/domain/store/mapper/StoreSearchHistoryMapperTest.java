package com.suseong01.bite.domain.store.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.List;

import com.suseong01.bite.domain.store.dto.StoreSearchHistoryRow;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;

/**
 * 최근 검색어 저장 SQL 확인. FUNC-STORE-004, AC-STORE-004-05
 * 실행 중인 MySQL이 필요하다. MyBatis 계층만 띄우며(@MybatisTest), 테스트에서 넣은 데이터는 롤백된다.
 */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class StoreSearchHistoryMapperTest {

	@Autowired
	private StoreSearchHistoryMapper mapper;

	@Autowired
	private JdbcTemplate jdbc;

	private long memberId;
	private long otherMemberId;

	@BeforeEach
	void setUp() {
		memberId = insertMember("sh-1@test.local", "검색회원1");
		otherMemberId = insertMember("sh-2@test.local", "검색회원2");
	}

	private long insertMember(String email, String nickname) {
		GeneratedKeyHolder keyHolder = new GeneratedKeyHolder();
		jdbc.update(con -> {
			var ps = con.prepareStatement("INSERT INTO member (email, nickname) VALUES (?, ?)", new String[] {"id"});
			ps.setString(1, email);
			ps.setString(2, nickname);
			return ps;
		}, keyHolder);
		return keyHolder.getKey().longValue();
	}

	private void insertHistory(long member, String keyword, LocalDateTime searchedAt) {
		jdbc.update("INSERT INTO search_history (member_id, keyword, searched_at) VALUES (?, ?, ?)", member, keyword,
			searchedAt);
	}

	private List<String> keywordsNewestFirst(long member) {
		return jdbc.queryForList("SELECT keyword FROM search_history WHERE member_id = ? "
			+ "ORDER BY searched_at DESC, id DESC", String.class, member);
	}

	@Test
	@DisplayName("같은 검색어를 다시 저장하면 한 건으로 남고 검색 시각만 갱신된다")
	void upsertKeepsOneRow() {
		insertHistory(memberId, "멘야", LocalDateTime.of(2020, 1, 1, 0, 0));

		mapper.upsert(memberId, "멘야");

		assertThat(mapper.countByMember(memberId)).isEqualTo(1);
		LocalDateTime searchedAt = jdbc.queryForObject(
			"SELECT searched_at FROM search_history WHERE member_id = ? AND keyword = '멘야'", LocalDateTime.class,
			memberId);
		assertThat(searchedAt).isAfter(LocalDateTime.of(2020, 1, 1, 0, 0));
	}

	@Test
	@DisplayName("다른 검색어는 새로 쌓이고 다른 회원의 같은 검색어와는 별개다")
	void upsertNewKeywordAndOtherMember() {
		mapper.upsert(memberId, "멘야");
		mapper.upsert(memberId, "라멘");
		mapper.upsert(otherMemberId, "멘야");

		assertThat(mapper.countByMember(memberId)).isEqualTo(2);
		assertThat(mapper.countByMember(otherMemberId)).isEqualTo(1);
	}

	@Test
	@DisplayName("회원별 최신 10개만 남기고 오래된 것부터 지우며 다른 회원의 기록은 건드리지 않는다")
	void keepsLatestTenPerMember() {
		LocalDateTime base = LocalDateTime.of(2026, 12, 1, 0, 0);
		for (int i = 1; i <= 12; i++) {
			insertHistory(memberId, "검색어" + i, base.plusMinutes(i));
		}
		insertHistory(otherMemberId, "다른회원검색어", base);

		mapper.deleteOlderThanLatest(memberId, 10);

		assertThat(mapper.countByMember(memberId)).isEqualTo(10);
		assertThat(keywordsNewestFirst(memberId)).first().isEqualTo("검색어12");
		assertThat(keywordsNewestFirst(memberId)).last().isEqualTo("검색어3");
		assertThat(mapper.countByMember(otherMemberId)).isEqualTo(1);
	}

	@Test
	@DisplayName("10개 이하면 아무것도 지우지 않는다")
	void keepsAllWhenUnderLimit() {
		mapper.upsert(memberId, "멘야");
		mapper.upsert(memberId, "라멘");

		mapper.deleteOlderThanLatest(memberId, 10);

		assertThat(mapper.countByMember(memberId)).isEqualTo(2);
	}

	// ---------- 조회·삭제 (FUNC-STORE-016) ----------

	private long historyId(long member, String keyword) {
		return jdbc.queryForObject("SELECT id FROM search_history WHERE member_id = ? AND keyword = ?", Long.class,
			member, keyword);
	}

	@Test
	@DisplayName("내 기록만 최신순(같은 시각은 ID 내림차순)으로 limit 개까지 읽는다")
	void findRecentNewestFirst() {
		LocalDateTime base = LocalDateTime.of(2026, 12, 1, 9, 0);
		insertHistory(memberId, "오래된", base);
		insertHistory(memberId, "같은시각1", base.plusMinutes(1));
		insertHistory(memberId, "같은시각2", base.plusMinutes(1));
		insertHistory(otherMemberId, "남의검색", base.plusMinutes(2));

		assertThat(mapper.findRecent(memberId, 10))
			.extracting(StoreSearchHistoryRow::getKeyword)
			.containsExactly("같은시각2", "같은시각1", "오래된");
		assertThat(mapper.findRecent(memberId, 2)).hasSize(2);
		assertThat(mapper.findRecent(memberId, 10).get(2).getSearchedAt()).isEqualTo(base);
		assertThat(mapper.findRecent(memberId, 10).get(2).getHistoryId()).isEqualTo(historyId(memberId, "오래된"));
	}

	@Test
	@DisplayName("남의 기록은 지우지 못하고 그대로 남는다 (AC-STORE-016-03)")
	void cannotDeleteOthersHistory() {
		insertHistory(otherMemberId, "남의검색", LocalDateTime.of(2026, 12, 1, 9, 0));
		long others = historyId(otherMemberId, "남의검색");

		assertThat(mapper.deleteByIdAndMember(others, memberId)).isZero();
		assertThat(mapper.countByMember(otherMemberId)).isEqualTo(1);
		assertThat(mapper.deleteByIdAndMember(others, otherMemberId)).isEqualTo(1);
		assertThat(mapper.deleteByIdAndMember(others, otherMemberId)).isZero();
	}

	@Test
	@DisplayName("전체 삭제는 내 기록만 지우고 지운 수를 돌려준다")
	void deleteAllMine() {
		mapper.upsert(memberId, "멘야");
		mapper.upsert(memberId, "라멘");
		mapper.upsert(otherMemberId, "멘야");

		assertThat(mapper.deleteAllByMember(memberId)).isEqualTo(2);
		assertThat(mapper.deleteAllByMember(memberId)).isZero();
		assertThat(mapper.countByMember(otherMemberId)).isEqualTo(1);
	}
}
