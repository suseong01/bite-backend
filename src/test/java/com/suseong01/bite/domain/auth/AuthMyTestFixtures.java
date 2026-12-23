package com.suseong01.bite.domain.auth;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import org.springframework.beans.BeanUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.test.util.ReflectionTestUtils;

import com.suseong01.bite.domain.auth.dto.AuthMyCredentialRow;
import com.suseong01.bite.domain.auth.dto.AuthMyProfileRow;
import com.suseong01.bite.domain.auth.mapper.AuthMyMapper;

/**
 * 내 정보·수정·탈퇴 테스트용 가짜 Mapper. DB 없이 Service·Controller 규칙을 검증할 때 쓴다.
 */
public final class AuthMyTestFixtures {

	private AuthMyTestFixtures() {
	}

	/** 가짜 DB 의 member 한 줄 */
	public static class FakeMember {

		public Long id;
		public String email;
		public String nickname;
		public String passwordHash;
		public String profileImageKey;
		public String status = "ACTIVE";
		public boolean hasGoogle;
		public long reviewCount;
		public long followerCount;
		public long followingCount;

		public FakeMember(Long id, String email, String nickname, String passwordHash) {
			this.id = id;
			this.email = email;
			this.nickname = nickname;
			this.passwordHash = passwordHash;
		}
	}

	public static class FakeAuthMyMapper implements AuthMyMapper {

		public final Map<Long, FakeMember> members = new HashMap<>();
		public final Set<Long> deletedSocialMemberIds = new HashSet<>();
		public final List<Long> deletedRefreshMemberIds = new ArrayList<>();

		/** 닉네임 UPDATE 를 몇 번 불렀는지 */
		public int nicknameUpdateCalls = 0;
		/** true 면 닉네임 UPDATE 가 UNIQUE 위반으로 실패한다(동시 변경 흉내) */
		public boolean nicknameUpdateDuplicate = false;
		/** 해시를 읽은 직후 실행된다. 읽은 뒤 다른 요청이 끼어드는 동시 요청을 흉내 낼 때 쓴다. */
		public Runnable afterCredentialRead = () -> {
		};

		public FakeMember put(FakeMember member) {
			members.put(member.id, member);
			return member;
		}

		private Optional<FakeMember> active(Long id) {
			return Optional.ofNullable(members.get(id)).filter(m -> "ACTIVE".equals(m.status));
		}

		@Override
		public Optional<AuthMyProfileRow> findProfileById(Long memberId) {
			return active(memberId).map(m -> {
				AuthMyProfileRow row = BeanUtils.instantiateClass(AuthMyProfileRow.class);
				ReflectionTestUtils.setField(row, "id", m.id);
				ReflectionTestUtils.setField(row, "email", m.email);
				ReflectionTestUtils.setField(row, "nickname", m.nickname);
				ReflectionTestUtils.setField(row, "profileImageKey", m.profileImageKey);
				ReflectionTestUtils.setField(row, "role", "USER");
				ReflectionTestUtils.setField(row, "hasPassword", m.passwordHash != null);
				ReflectionTestUtils.setField(row, "hasGoogle", m.hasGoogle);
				ReflectionTestUtils.setField(row, "reviewCount", m.reviewCount);
				ReflectionTestUtils.setField(row, "followerCount", m.followerCount);
				ReflectionTestUtils.setField(row, "followingCount", m.followingCount);
				return row;
			});
		}

		@Override
		public Optional<String> findNicknameById(Long memberId) {
			return active(memberId).map(m -> m.nickname);
		}

		@Override
		public boolean existsNicknameOfOthers(String nickname, Long memberId) {
			return members.values().stream().anyMatch(m -> !m.id.equals(memberId) && m.nickname.equals(nickname));
		}

		@Override
		public int updateNickname(Long memberId, String nickname) {
			nicknameUpdateCalls++;
			if (nicknameUpdateDuplicate) {
				throw new DuplicateKeyException("uk_member_nickname");
			}
			return active(memberId).map(m -> {
				m.nickname = nickname;
				return 1;
			}).orElse(0);
		}

		@Override
		public Optional<AuthMyCredentialRow> findCredentialById(Long memberId) {
			Optional<AuthMyCredentialRow> found = active(memberId).map(m -> {
				AuthMyCredentialRow row = BeanUtils.instantiateClass(AuthMyCredentialRow.class);
				ReflectionTestUtils.setField(row, "id", m.id);
				ReflectionTestUtils.setField(row, "passwordHash", m.passwordHash);
				return row;
			});
			afterCredentialRead.run();
			return found;
		}

		/** 실제 SQL 처럼 "읽어 둔 해시와 지금 값이 같을 때만"(NULL 포함) 바꾸고 바뀐 행 수를 돌려준다. */
		@Override
		public int updatePasswordHash(Long memberId, String expectedHash, String newHash) {
			return active(memberId).filter(m -> Objects.equals(m.passwordHash, expectedHash)).map(m -> {
				m.passwordHash = newHash;
				return 1;
			}).orElse(0);
		}

		@Override
		public int withdrawMember(Long memberId) {
			return active(memberId).map(m -> {
				m.status = "WITHDRAWN";
				m.email = "withdrawn_" + m.id + "@deleted.bite";
				m.nickname = "탈퇴회원_" + m.id;
				m.passwordHash = null;
				m.profileImageKey = null;
				return 1;
			}).orElse(0);
		}

		@Override
		public Optional<String> findProfileImageKeyForUpdate(Long memberId) {
			return active(memberId).map(m -> m.profileImageKey);
		}

		@Override
		public int updateProfileImageKey(Long memberId, String profileImageKey) {
			return active(memberId).map(m -> {
				m.profileImageKey = profileImageKey;
				return 1;
			}).orElse(0);
		}

		@Override
		public int deleteSocialAccountsByMemberId(Long memberId) {
			deletedSocialMemberIds.add(memberId);
			return 1;
		}

		@Override
		public int deleteRefreshTokensByMemberId(Long memberId) {
			deletedRefreshMemberIds.add(memberId);
			return 1;
		}
	}
}
