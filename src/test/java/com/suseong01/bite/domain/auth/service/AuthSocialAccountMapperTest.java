package com.suseong01.bite.domain.auth.mapper;

import static org.assertj.core.api.Assertions.*;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * social_account 매퍼 SQL 확인. FUNC-AUTH-006, FUNC-AUTH-007
 * 실행 중인 MySQL이 필요하다. MyBatis 계층만 띄우며(@MybatisTest), 테스트에서 넣은 회원·연결은 롤백된다.
 */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class AuthSocialAccountMapperTest {

	private static final String GOOGLE = "GOOGLE";

	@Autowired
	private AuthSocialAccountMapper mapper;

	@Autowired
	private JdbcTemplate jdbc;

	private Long insertMember(String email, String nickname) {
		jdbc.update("INSERT INTO member (email, nickname) VALUES (?, ?)", email, nickname);
		return jdbc.queryForObject("SELECT id FROM member WHERE email = ?", Long.class, email);
	}

	@Test
	@DisplayName("저장한 구글 연결을 sub 로 찾고, 회원 기준으로 연결 여부를 확인한다")
	void insertThenFindAndExists() {
		Long memberId = insertMember("google-map-1@bite.test", "구글매퍼1");
		Long otherId = insertMember("google-map-2@bite.test", "구글매퍼2");

		mapper.insertSocialAccount(memberId, GOOGLE, "test-sub-1");

		assertThat(mapper.findMemberIdByProviderUser(GOOGLE, "test-sub-1")).contains(memberId);
		assertThat(mapper.findMemberIdByProviderUser(GOOGLE, "unknown-sub")).isEmpty();
		assertThat(mapper.existsByMemberIdAndProvider(memberId, GOOGLE)).isTrue();
		assertThat(mapper.existsByMemberIdAndProvider(otherId, GOOGLE)).isFalse();
	}

	@Test
	@DisplayName("AC-AUTH-007-05: 같은 구글 계정(sub)은 한 번만 저장되고, 두 번째는 DuplicateKeyException 이다")
	void sameSubCannotBeStoredTwice() {
		Long first = insertMember("google-map-3@bite.test", "구글매퍼3");
		Long second = insertMember("google-map-4@bite.test", "구글매퍼4");
		mapper.insertSocialAccount(first, GOOGLE, "test-sub-2");

		assertThatThrownBy(() -> mapper.insertSocialAccount(second, GOOGLE, "test-sub-2")).isInstanceOf(
			DuplicateKeyException.class);
	}

	@Test
	@DisplayName("AC-AUTH-007-04: 한 회원에는 구글 계정이 하나만 연결된다")
	void oneGoogleAccountPerMember() {
		Long memberId = insertMember("google-map-5@bite.test", "구글매퍼5");
		mapper.insertSocialAccount(memberId, GOOGLE, "test-sub-3");

		assertThatThrownBy(() -> mapper.insertSocialAccount(memberId, GOOGLE, "test-sub-4")).isInstanceOf(
			DuplicateKeyException.class);
	}
}
