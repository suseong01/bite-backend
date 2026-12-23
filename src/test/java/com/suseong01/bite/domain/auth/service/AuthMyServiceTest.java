package com.suseong01.bite.domain.auth.service;

import static com.suseong01.bite.domain.auth.AuthMyTestFixtures.*;
import static com.suseong01.bite.domain.auth.AuthTestFixtures.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.time.LocalDateTime;
import java.util.List;

import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.suseong01.bite.domain.common.facade.CommonStorageFacade;
import com.suseong01.bite.domain.auth.dto.AuthMyNicknameResponse;
import com.suseong01.bite.domain.auth.dto.AuthMyProfileResponse;
import com.suseong01.bite.domain.auth.exception.AuthErrorCode;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.ErrorCode;
import com.suseong01.bite.global.exception.GlobalErrorCode;

/**
 * FUNC-AUTH-008 프로필 조회, FUNC-AUTH-009 닉네임·비밀번호 변경, FUNC-AUTH-010 비밀번호 최초 설정,
 * FUNC-AUTH-011 탈퇴(비밀번호 확인, 구글 재인증 토큰)의 수용 기준.
 * DB 대신 가짜 Mapper 를 쓰므로 @Transactional 의 롤백은 여기서 확인하지 않는다.
 */
class AuthMyServiceTest {

	private static final Long ID = 7L;
	private static final String PASSWORD = "bite1234";

	private final FakeAuthMyMapper myMapper = new FakeAuthMyMapper();
	private final FakeAuthRefreshTokenMapper refreshMapper = new FakeAuthRefreshTokenMapper();
	private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);
	private final AuthReauthTokenProvider reauthProvider = new AuthReauthTokenProvider(jwtProperties());

	private final CommonStorageFacade storageFacade = mock(CommonStorageFacade.class);

	private AuthMyService service;
	private FakeMember me;

	@BeforeEach
	void setUp() {
		me = myMapper.put(new FakeMember(ID, "bite@example.com", "라멘러버", passwordEncoder.encode(PASSWORD)));
		service = new AuthMyService(myMapper, refreshMapper, passwordEncoder, reauthProvider, storageFacade);
		// 탈퇴는 커밋 후 작업을 등록하므로 트랜잭션 동기화를 켜 둔다.
		TransactionSynchronizationManager.initSynchronization();
	}

	@AfterEach
	void tearDown() {
		TransactionSynchronizationManager.clearSynchronization();
	}

	@Test
	@DisplayName("FUNC-AUTH-013: 프로필 사진은 키가 아니라 전체 URL 로 준다")
	void profileImageIsFullUrl() {
		me.profileImageKey = "profiles/7/a.jpg";
		when(storageFacade.toUrl("profiles/7/a.jpg")).thenReturn("https://cdn.bite.example/profiles/7/a.jpg");

		assertThat(service.getProfile(ID).profileImageUrl())
			.isEqualTo("https://cdn.bite.example/profiles/7/a.jpg");
	}

	@Test
	@DisplayName("FUNC-AUTH-013: 탈퇴하면 커밋 뒤에 프로필 사진을 지운다")
	void withdrawDeletesProfileImageAfterCommit() {
		me.profileImageKey = "profiles/7/a.jpg";

		service.withdraw(ID, PASSWORD, null);

		verify(storageFacade, never()).deleteQuietly(any());
		TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
		verify(storageFacade).deleteQuietly(List.of("profiles/7/a.jpg"));
	}

	private void assertError(ThrowingCallable call, ErrorCode expected) {
		assertThatThrownBy(call).isInstanceOf(BusinessException.class)
			.satisfies(e -> assertThat(((BusinessException)e).getErrorCode()).isEqualTo(expected));
	}

	@Test
	@DisplayName("AC-AUTH-008-01, 02: 프로필에 닉네임·이메일·개수가 담기고, 비밀번호 해시는 hasPassword 로만 나온다")
	void profileContainsCountsAndFlags() {
		me.reviewCount = 23;
		me.followerCount = 12;
		me.followingCount = 5;
		me.hasGoogle = true;

		AuthMyProfileResponse profile = service.getProfile(ID);

		assertThat(profile.memberId()).isEqualTo(ID);
		assertThat(profile.email()).isEqualTo("bite@example.com");
		assertThat(profile.nickname()).isEqualTo("라멘러버");
		assertThat(profile.role()).isEqualTo("USER");
		assertThat(profile.hasPassword()).isTrue();
		assertThat(profile.hasGoogle()).isTrue();
		assertThat(profile.reviewCount()).isEqualTo(23);
		assertThat(profile.followerCount()).isEqualTo(12);
		assertThat(profile.followingCount()).isEqualTo(5);
		assertThat(profile.profileImageUrl()).isNull();
	}

	@Test
	@DisplayName("AC-AUTH-008-02: 구글로만 가입한 회원은 hasPassword=false")
	void googleOnlyMemberHasNoPassword() {
		me.passwordHash = null;
		assertThat(service.getProfile(ID).hasPassword()).isFalse();
	}

	@Test
	@DisplayName("AC-AUTH-008-05: 탈퇴한 회원의 프로필 조회는 MEMBER_NOT_FOUND")
	void withdrawnMemberProfileNotFound() {
		me.status = "WITHDRAWN";
		assertError(() -> service.getProfile(ID), AuthErrorCode.MEMBER_NOT_FOUND);
	}

	@Test
	@DisplayName("AC-AUTH-009-01: 사용 가능한 닉네임으로 바꾸면 저장된다")
	void changeNicknameSaves() {
		AuthMyNicknameResponse response = service.changeNickname(ID, "국밥러버");

		assertThat(response.nickname()).isEqualTo("국밥러버");
		assertThat(me.nickname).isEqualTo("국밥러버");
	}

	@Test
	@DisplayName("지금 닉네임과 같으면 바꾸지 않고 성공한다")
	void sameNicknameDoesNotUpdate() {
		AuthMyNicknameResponse response = service.changeNickname(ID, "라멘러버");

		assertThat(response.nickname()).isEqualTo("라멘러버");
		assertThat(myMapper.nicknameUpdateCalls).isZero();
	}

	@Test
	@DisplayName("AC-AUTH-009-02: 다른 회원이 쓰는 닉네임은 NICKNAME_DUPLICATE")
	void duplicateNickname() {
		myMapper.put(new FakeMember(8L, "other@example.com", "국밥러버", passwordEncoder.encode(PASSWORD)));

		assertError(() -> service.changeNickname(ID, "국밥러버"), AuthErrorCode.NICKNAME_DUPLICATE);
		assertThat(me.nickname).isEqualTo("라멘러버");
	}

	@Test
	@DisplayName("동시 변경으로 UNIQUE 위반이 나도 NICKNAME_DUPLICATE")
	void concurrentNicknameChange() {
		myMapper.nicknameUpdateDuplicate = true;
		assertError(() -> service.changeNickname(ID, "국밥러버"), AuthErrorCode.NICKNAME_DUPLICATE);
	}

	@Test
	@DisplayName("AC-AUTH-009-04: 비밀번호를 바꾸면 새 비밀번호가 저장되고 모든 기기의 Refresh 가 폐기된다")
	void changePasswordRevokesAllRefresh() {
		refreshMapper.insertRefreshToken(ID, "hash-phone", LocalDateTime.now().plusDays(14));
		refreshMapper.insertRefreshToken(ID, "hash-laptop", LocalDateTime.now().plusDays(14));
		refreshMapper.insertRefreshToken(8L, "hash-other", LocalDateTime.now().plusDays(14));

		service.changePassword(ID, PASSWORD, "newbite5678");

		assertThat(passwordEncoder.matches("newbite5678", me.passwordHash)).isTrue();
		assertThat(refreshMapper.rows).filteredOn(r -> r.getMemberId().equals(ID))
			.allSatisfy(r -> assertThat(r.getRevokedAt()).isNotNull());
		assertThat(refreshMapper.rows).filteredOn(r -> r.getMemberId().equals(8L))
			.allSatisfy(r -> assertThat(r.getRevokedAt()).isNull());
	}

	@Test
	@DisplayName("AC-AUTH-009-03: 현재 비밀번호가 틀리면 LOGIN_FAILED 이고 아무것도 바뀌지 않는다")
	void wrongCurrentPassword() {
		String before = me.passwordHash;
		refreshMapper.insertRefreshToken(ID, "hash-phone", LocalDateTime.now().plusDays(14));

		assertError(() -> service.changePassword(ID, "wrong1234", "newbite5678"), AuthErrorCode.LOGIN_FAILED);

		assertThat(me.passwordHash).isEqualTo(before);
		assertThat(refreshMapper.rows.get(0).getRevokedAt()).isNull();
	}

	@Test
	@DisplayName("비밀번호가 있는 회원이 현재 비밀번호를 빠뜨리면 INVALID_INPUT")
	void missingCurrentPassword() {
		assertError(() -> service.changePassword(ID, null, "newbite5678"), GlobalErrorCode.INVALID_INPUT);
		assertError(() -> service.changePassword(ID, "  ", "newbite5678"), GlobalErrorCode.INVALID_INPUT);
	}

	@Test
	@DisplayName("AC-AUTH-009-05: 새 비밀번호가 현재와 같으면 INVALID_INPUT")
	void newPasswordSameAsCurrent() {
		assertError(() -> service.changePassword(ID, PASSWORD, PASSWORD), GlobalErrorCode.INVALID_INPUT);
	}

	@Test
	@DisplayName("AC-AUTH-010-01: 비밀번호 없는 회원은 현재 비밀번호 없이 설정할 수 있고, 보낸 currentPassword 는 무시된다")
	void firstPasswordSetting() {
		me.passwordHash = null;
		refreshMapper.insertRefreshToken(ID, "hash-phone", LocalDateTime.now().plusDays(14));

		service.changePassword(ID, "아무거나", "newbite5678");

		assertThat(passwordEncoder.matches("newbite5678", me.passwordHash)).isTrue();
		assertThat(refreshMapper.rows.get(0).getRevokedAt()).isNotNull();
	}

	@Test
	@DisplayName("AC-AUTH-010-04: 읽은 뒤 다른 요청이 먼저 비밀번호를 정하면 INVALID_INPUT 이고 덮어쓰지 않는다")
	void concurrentFirstSetting() {
		me.passwordHash = null;
		myMapper.afterCredentialRead = () -> me.passwordHash = passwordEncoder.encode("first1234");

		assertError(() -> service.changePassword(ID, null, "second1234"), GlobalErrorCode.INVALID_INPUT);

		assertThat(passwordEncoder.matches("first1234", me.passwordHash)).isTrue();
	}

	@Test
	@DisplayName("AC-AUTH-011-01: 맞는 비밀번호로 탈퇴하면 WITHDRAWN 이 되고 이메일·닉네임이 익명 값으로 바뀐다")
	void withdrawAnonymizesMember() {
		me.profileImageKey = "profile/7.png";

		service.withdraw(ID, PASSWORD, null);

		assertThat(me.status).isEqualTo("WITHDRAWN");
		assertThat(me.email).isEqualTo("withdrawn_7@deleted.bite");
		assertThat(me.nickname).isEqualTo("탈퇴회원_7");
		assertThat(me.passwordHash).isNull();
		assertThat(me.profileImageKey).isNull();
	}

	@Test
	@DisplayName("AC-AUTH-011-04: 탈퇴하면 구글 연결과 Refresh 행이 지워진다")
	void withdrawDeletesSocialAndRefresh() {
		service.withdraw(ID, PASSWORD, null);

		assertThat(myMapper.deletedSocialMemberIds).contains(ID);
		assertThat(myMapper.deletedRefreshMemberIds).contains(ID);
	}

	@Test
	@DisplayName("비밀번호가 틀리면 LOGIN_FAILED 이고 탈퇴되지 않는다")
	void withdrawWithWrongPassword() {
		assertError(() -> service.withdraw(ID, "wrong1234", null), AuthErrorCode.LOGIN_FAILED);

		assertThat(me.status).isEqualTo("ACTIVE");
		assertThat(myMapper.deletedRefreshMemberIds).isEmpty();
	}

	@Test
	@DisplayName("비밀번호가 없는(구글 가입) 회원이 비밀번호로 탈퇴를 요청하면 INVALID_INPUT")
	void googleOnlyMemberCannotWithdrawWithPassword() {
		me.passwordHash = null;

		assertError(() -> service.withdraw(ID, PASSWORD, null), GlobalErrorCode.INVALID_INPUT);
		assertThat(me.status).isEqualTo("ACTIVE");
	}

	@Test
	@DisplayName("이미 탈퇴한 회원이 다시 탈퇴를 요청하면 MEMBER_NOT_FOUND")
	void withdrawTwice() {
		service.withdraw(ID, PASSWORD, null);
		assertError(() -> service.withdraw(ID, PASSWORD, null), AuthErrorCode.MEMBER_NOT_FOUND);
	}

	@Test
	@DisplayName("AC-AUTH-011-02: 구글 전용 회원이 본인 재인증 토큰으로 탈퇴하면 WITHDRAWN 이 되고 구글 연결·Refresh 가 지워진다")
	void googleOnlyMemberWithdrawsWithReauthToken() {
		me.passwordHash = null;

		service.withdraw(ID, null, reauthProvider.createWithdrawToken(ID));

		assertThat(me.status).isEqualTo("WITHDRAWN");
		assertThat(myMapper.deletedSocialMemberIds).contains(ID);
		assertThat(myMapper.deletedRefreshMemberIds).contains(ID);
	}

	@Test
	@DisplayName("비밀번호가 있는 회원도 유효한 재인증 토큰이면 탈퇴할 수 있다")
	void passwordMemberCanWithdrawWithReauthToken() {
		service.withdraw(ID, null, reauthProvider.createWithdrawToken(ID));

		assertThat(me.status).isEqualTo("WITHDRAWN");
	}

	@Test
	@DisplayName("비밀번호와 토큰이 둘 다 오면 토큰을 먼저 검증한다: 토큰이 틀리면 비밀번호가 맞아도 REAUTH_REQUIRED")
	void tokenIsCheckedFirstWhenBothSent() {
		assertError(() -> service.withdraw(ID, PASSWORD, "not-a-token"), AuthErrorCode.REAUTH_REQUIRED);

		assertThat(me.status).isEqualTo("ACTIVE");
	}

	@Test
	@DisplayName("비밀번호와 토큰이 둘 다 없거나 비어 있으면 INVALID_INPUT")
	void neitherPasswordNorToken() {
		assertError(() -> service.withdraw(ID, null, null), GlobalErrorCode.INVALID_INPUT);
		assertError(() -> service.withdraw(ID, " ", ""), GlobalErrorCode.INVALID_INPUT);

		assertThat(me.status).isEqualTo("ACTIVE");
	}

	@Test
	@DisplayName("다른 회원의 재인증 토큰이면 REAUTH_REQUIRED 이고 탈퇴되지 않는다")
	void otherMembersTokenIsRejected() {
		assertError(() -> service.withdraw(ID, null, reauthProvider.createWithdrawToken(99L)),
			AuthErrorCode.REAUTH_REQUIRED);

		assertThat(me.status).isEqualTo("ACTIVE");
	}

	@Test
	@DisplayName("재인증 쿠키 값(purpose 가 다른 토큰)은 탈퇴 토큰으로 쓸 수 없다")
	void cookieValueIsNotAWithdrawToken() {
		assertError(() -> service.withdraw(ID, null, reauthProvider.createCookieValue("7")),
			AuthErrorCode.REAUTH_REQUIRED);
	}
}
