package com.suseong01.bite.domain.follow.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;

import com.suseong01.bite.domain.follow.dto.FollowMemberRow;
import com.suseong01.bite.domain.follow.dto.FollowProfileRow;

/**
 * 팔로우 매퍼 SQL 확인. FUNC-FOLLOW-001, 002, 003, 005
 * 실행 중인 MySQL이 필요하다. 테스트에서 넣은 데이터는 롤백된다. 시드 회원과 겹치지 않게 닉네임에 "팔테" 를 쓴다.
 */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class FollowMapperTest {

	@Autowired
	private FollowMapper mapper;

	@Autowired
	private JdbcTemplate jdbc;

	private long member(String nickname) {
		jdbc.update("INSERT INTO member (email, nickname) VALUES (?, ?)", nickname + "@follow.test", nickname);
		return jdbc.queryForObject("SELECT id FROM member WHERE nickname = ?", Long.class, nickname);
	}

	private void followAt(long follower, long following, int minute) {
		jdbc.update("INSERT INTO member_follow (follower_id, following_id, created_at) VALUES (?, ?, ?)", follower,
			following, LocalDateTime.of(2026, 12, 1, 12, minute));
	}

	private void withdraw(long id) {
		jdbc.update("UPDATE member SET status = 'WITHDRAWN' WHERE id = ?", id);
	}

	@Test
	@DisplayName("같은 대상을 두 번 팔로우해도 한 행이고, 없는 행을 지워도 된다 (AC-FOLLOW-001-03, 04)")
	void idempotent() {
		long me = member("팔테나");
		long target = member("팔테대상");

		mapper.insertIgnore(me, target);
		mapper.insertIgnore(me, target);
		assertThat(mapper.countFollowings(me)).isEqualTo(1);

		mapper.delete(me, target);
		mapper.delete(me, target);
		assertThat(mapper.countFollowings(me)).isZero();
	}

	@Test
	@DisplayName("목록은 최근 팔로우순이고 탈퇴 회원이 빠지며 맞팔을 표시한다 (AC-FOLLOW-002-01~03)")
	void lists() {
		long me = member("팔테나");
		long older = member("팔테가");
		long newer = member("팔테다");
		long gone = member("팔테탈퇴");
		followAt(older, me, 1);
		followAt(newer, me, 2);
		followAt(gone, me, 3);
		followAt(me, older, 4);
		withdraw(gone);

		assertThat(mapper.findFollowers(me, me, 0, 20)).extracting(FollowMemberRow::getMemberId)
			.containsExactly(newer, older);
		assertThat(mapper.findFollowers(me, me, 0, 20)).extracting(FollowMemberRow::isFollowedByMe)
			.containsExactly(false, true);
		assertThat(mapper.countFollowers(me)).isEqualTo(2);
		assertThat(mapper.findFollowings(me, me, 0, 20)).extracting(FollowMemberRow::getMemberId)
			.containsExactly(older);

		FollowProfileRow profile = mapper.findProfile(me, null).orElseThrow();
		assertThat(profile.getFollowerCount()).isEqualTo(2);
		assertThat(profile.getFollowingCount()).isEqualTo(1);
		assertThat(mapper.findProfile(gone, null)).isEmpty();
	}

	@Test
	@DisplayName("검색은 완전 일치, 앞부분 일치, 그 외 순이고 본인·탈퇴 회원이 빠진다 (AC-FOLLOW-005-01, 02)")
	void searchOrder() {
		long me = member("팔테라멘나");
		long middle = member("홍대팔테라멘");
		long prefix = member("팔테라멘장인");
		long exact = member("팔테라멘");
		withdraw(member("팔테라멘탈퇴"));

		assertThat(mapper.searchByNickname("팔테라멘", "팔테라멘", me, 0, 20))
			.extracting(FollowMemberRow::getMemberId)
			.containsExactly(exact, prefix, middle);
		assertThat(mapper.countByNickname("팔테라멘", me)).isEqualTo(3);
	}

	@Test
	@DisplayName("이스케이프한 %는 글자 그대로 찾는다 (AC-FOLLOW-005-05)")
	void searchPercent() {
		long me = member("팔테나");
		long percent = member("팔테100%");
		member("팔테100점");

		assertThat(mapper.searchByNickname("팔테100%", "팔테100!%", me, 0, 20))
			.extracting(FollowMemberRow::getMemberId)
			.containsExactly(percent);
	}
}
