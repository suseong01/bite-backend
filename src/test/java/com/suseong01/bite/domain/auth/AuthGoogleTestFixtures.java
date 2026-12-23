package com.suseong01.bite.domain.auth;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.test.util.ReflectionTestUtils;

import com.suseong01.bite.domain.auth.dto.AuthGoogleProfile;
import com.suseong01.bite.domain.auth.dto.AuthMemberRow;
import com.suseong01.bite.domain.auth.mapper.AuthMemberMapper;
import com.suseong01.bite.domain.auth.mapper.AuthSocialAccountMapper;

/**
 * 구글 로그인 테스트에서 쓰는 가짜 Mapper 와 도우미. DB 없이 회원 정하기 규칙을 검증할 때 쓴다.
 * FUNC-AUTH-006, FUNC-AUTH-007
 */
public final class AuthGoogleTestFixtures {

	private AuthGoogleTestFixtures() {
	}

	public static AuthGoogleProfile profile(String sub, String email, boolean emailVerified, String name) {
		return new AuthGoogleProfile(sub, email, emailVerified, name);
	}

	/** DB 대신 메모리에 회원을 둔다. 가입(insertMember)하면 실제 DB 의 AUTO_INCREMENT 처럼 id 를 채워 준다. */
	public static class FakeAuthGoogleMemberMapper implements AuthMemberMapper {

		private final Map<Long, AuthMemberRow> members = new LinkedHashMap<>();
		private long nextId = 100L;

		public void put(AuthMemberRow member) {
			members.put(member.getId(), member);
		}

		public List<AuthMemberRow> all() {
			return List.copyOf(members.values());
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
			ReflectionTestUtils.setField(member, "id", nextId++);
			members.put(member.getId(), member);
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

	/** DB 대신 메모리에 social_account 행을 둔다. 실제 UNIQUE 규칙처럼 중복 저장이면 DuplicateKeyException 을 던진다. */
	public static class FakeAuthSocialAccountMapper implements AuthSocialAccountMapper {

		/** social_account 한 행 */
		public record SavedLink(Long memberId, String provider, String providerUserId) {
		}

		public final List<SavedLink> links = new ArrayList<>();

		@Override
		public Optional<Long> findMemberIdByProviderUser(String provider, String providerUserId) {
			return links.stream()
				.filter(l -> l.provider().equals(provider) && l.providerUserId().equals(providerUserId))
				.map(SavedLink::memberId)
				.findFirst();
		}

		@Override
		public boolean existsByMemberIdAndProvider(Long memberId, String provider) {
			return links.stream().anyMatch(l -> l.memberId().equals(memberId) && l.provider().equals(provider));
		}

		@Override
		public void insertSocialAccount(Long memberId, String provider, String providerUserId) {
			// UNIQUE(provider, provider_user_id) 와 UNIQUE(member_id, provider)
			if (findMemberIdByProviderUser(provider, providerUserId).isPresent() || existsByMemberIdAndProvider(
				memberId, provider)) {
				throw new DuplicateKeyException("duplicate social_account");
			}
			links.add(new SavedLink(memberId, provider, providerUserId));
		}
	}
}
