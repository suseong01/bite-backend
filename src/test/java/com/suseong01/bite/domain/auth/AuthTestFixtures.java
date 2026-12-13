package com.suseong01.bite.domain.auth;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.beans.BeanUtils;
import org.springframework.test.util.ReflectionTestUtils;

import com.suseong01.bite.domain.auth.dto.AuthMemberRow;
import com.suseong01.bite.domain.auth.dto.AuthRefreshTokenRow;
import com.suseong01.bite.domain.auth.mapper.AuthMemberMapper;
import com.suseong01.bite.domain.auth.mapper.AuthRefreshTokenMapper;
import com.suseong01.bite.global.security.JwtProperties;

/**
 * auth 도메인 테스트에서 쓰는 가짜 Mapper와 도우미. DB 없이 Service·Controller 규칙을 검증할 때 쓴다.
 * 토큰 서명 키는 테스트 전용 값이며 실제 비밀키가 아니다.
 */
public final class AuthTestFixtures {

	private static final String TEST_SECRET = java.util.Base64.getEncoder()
		.encodeToString("test-only-secret-test-only-secret-1234".getBytes(StandardCharsets.UTF_8));

	private AuthTestFixtures() {
	}

	public static JwtProperties jwtProperties() {
		return new JwtProperties(TEST_SECRET, Duration.ofMinutes(30), Duration.ofDays(14));
	}

	/** status: ACTIVE / WITHDRAWN. passwordHash 가 null 이면 구글 전용 회원이다. */
	public static AuthMemberRow member(Long id, String email, String passwordHash, String status) {
		AuthMemberRow row = AuthMemberRow.builder()
			.email(email)
			.passwordHash(passwordHash)
			.nickname("닉네임" + id)
			.build();
		ReflectionTestUtils.setField(row, "id", id);
		ReflectionTestUtils.setField(row, "status", status);
		return row;
	}

	/** DB 대신 메모리에 회원을 둔다. */
	public static class FakeAuthMemberMapper implements AuthMemberMapper {

		private final Map<Long, AuthMemberRow> members = new HashMap<>();

		public void put(AuthMemberRow member) {
			members.put(member.getId(), member);
		}

		public AuthMemberRow get(Long id) {
			return members.get(id);
		}

		@Override
		public boolean existsByEmail(String email) {
			return members.values().stream().anyMatch(m -> m.getEmail().equals(email));
		}

		@Override
		public boolean existsByNickname(String nickname) {
			return members.values().stream().anyMatch(m -> m.getNickname().equals(nickname));
		}

		@Override
		public void insertMember(AuthMemberRow member) {
			throw new UnsupportedOperationException("로그인 테스트에서는 가입을 쓰지 않는다");
		}

		@Override
		public Optional<AuthMemberRow> findById(Long id) {
			return Optional.ofNullable(members.get(id));
		}

		@Override
		public Optional<AuthMemberRow> findByEmail(String email) {
			return members.values().stream().filter(m -> m.getEmail().equals(email)).findFirst();
		}
	}

	/**
	 * DB 대신 메모리에 refresh_token 행을 둔다. 폐기는 실제 SQL 처럼 "아직 폐기 전인 행만" 바꾸고 바뀐 행 수를 돌려준다.
	 */
	public static class FakeAuthRefreshTokenMapper implements AuthRefreshTokenMapper {

		public final List<AuthRefreshTokenRow> rows = new ArrayList<>();

		/** 조회가 끝난 직후 실행된다. "조회와 폐기 사이에 다른 요청이 끼어드는" 동시 요청을 흉내 낼 때 쓴다. */
		public Runnable afterFind = () -> {
		};

		private long nextId = 1L;

		@Override
		public void insertRefreshToken(Long memberId, String tokenHash, LocalDateTime expiresAt) {
			AuthRefreshTokenRow row = BeanUtils.instantiateClass(AuthRefreshTokenRow.class);
			ReflectionTestUtils.setField(row, "id", nextId++);
			ReflectionTestUtils.setField(row, "memberId", memberId);
			ReflectionTestUtils.setField(row, "tokenHash", tokenHash);
			ReflectionTestUtils.setField(row, "expiresAt", expiresAt);
			rows.add(row);
		}

		@Override
		public Optional<AuthRefreshTokenRow> findByTokenHash(String tokenHash) {
			Optional<AuthRefreshTokenRow> found = rows.stream()
				.filter(r -> r.getTokenHash().equals(tokenHash))
				.findFirst()
				.map(FakeAuthRefreshTokenMapper::copyOf);
			afterFind.run();
			return found;
		}

		@Override
		public int revokeById(Long id, LocalDateTime now) {
			return (int)rows.stream()
				.filter(r -> r.getId().equals(id) && r.getRevokedAt() == null)
				.peek(r -> ReflectionTestUtils.setField(r, "revokedAt", now))
				.count();
		}

		@Override
		public int revokeByTokenHash(String tokenHash, LocalDateTime now) {
			return (int)rows.stream()
				.filter(r -> r.getTokenHash().equals(tokenHash) && r.getRevokedAt() == null)
				.peek(r -> ReflectionTestUtils.setField(r, "revokedAt", now))
				.count();
		}

		@Override
		public int revokeAllByMemberId(Long memberId, LocalDateTime now) {
			return (int)rows.stream()
				.filter(r -> r.getMemberId().equals(memberId) && r.getRevokedAt() == null)
				.peek(r -> ReflectionTestUtils.setField(r, "revokedAt", now))
				.count();
		}

		// 조회 결과는 그 시점의 사본이다. 이후 다른 요청이 행을 바꿔도 이미 읽은 값은 그대로다.
		private static AuthRefreshTokenRow copyOf(AuthRefreshTokenRow source) {
			AuthRefreshTokenRow copy = BeanUtils.instantiateClass(AuthRefreshTokenRow.class);
			ReflectionTestUtils.setField(copy, "id", source.getId());
			ReflectionTestUtils.setField(copy, "memberId", source.getMemberId());
			ReflectionTestUtils.setField(copy, "tokenHash", source.getTokenHash());
			ReflectionTestUtils.setField(copy, "expiresAt", source.getExpiresAt());
			ReflectionTestUtils.setField(copy, "revokedAt", source.getRevokedAt());
			return copy;
		}
	}
}
