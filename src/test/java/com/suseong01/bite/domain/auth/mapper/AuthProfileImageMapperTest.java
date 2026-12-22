package com.suseong01.bite.domain.auth.mapper;

import static org.assertj.core.api.Assertions.*;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * 프로필 사진 키 SQL 확인. FUNC-AUTH-013
 * 실행 중인 MySQL이 필요하다. MyBatis 계층만 띄우며(@MybatisTest), 테스트에서 넣은 회원은 롤백된다.
 */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class AuthProfileImageMapperTest {

	@Autowired
	private AuthMyMapper mapper;

	@Autowired
	private JdbcTemplate jdbc;

	@Test
	@DisplayName("키를 바꾸고 지울 수 있고, 사진이 없는 회원을 다시 지워도 1행이다")
	void updateAndReadKey() {
		jdbc.update("INSERT INTO member (email, nickname) VALUES (?, ?)", "profile-map@bite.test", "사진매퍼");
		Long memberId = jdbc.queryForObject("SELECT id FROM member WHERE email = ?", Long.class,
			"profile-map@bite.test");

		assertThat(mapper.findProfileImageKeyForUpdate(memberId)).isEmpty();
		assertThat(mapper.updateProfileImageKey(memberId, "profiles/test/a.jpg")).isEqualTo(1);
		assertThat(mapper.findProfileImageKeyForUpdate(memberId)).contains("profiles/test/a.jpg");
		assertThat(mapper.updateProfileImageKey(memberId, null)).isEqualTo(1);
		assertThat(mapper.updateProfileImageKey(memberId, null)).isEqualTo(1);
		assertThat(mapper.findProfileImageKeyForUpdate(memberId)).isEmpty();
	}
}
