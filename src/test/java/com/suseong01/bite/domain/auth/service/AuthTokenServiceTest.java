package com.suseong01.bite.domain.auth.service;

import static com.suseong01.bite.domain.auth.AuthTestFixtures.*;
import static org.assertj.core.api.Assertions.*;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import com.suseong01.bite.domain.common.facade.CommonStorageFacade;
import com.suseong01.bite.domain.auth.dto.AuthLoginRequest;
import com.suseong01.bite.domain.auth.dto.AuthRefreshTokenRow;
import com.suseong01.bite.domain.auth.dto.AuthTokenResult;
import com.suseong01.bite.domain.auth.exception.AuthErrorCode;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.ErrorCode;
import com.suseong01.bite.global.exception.GlobalErrorCode;
import com.suseong01.bite.global.security.JwtProperties;
import com.suseong01.bite.global.security.JwtTokenProvider;
import com.suseong01.bite.global.util.HashUtils;

/**
 * FUNC-AUTH-003 로그인, FUNC-AUTH-004 토큰 재발급, FUNC-AUTH-005 로그아웃의 수용 기준.
 * DB 대신 가짜 Mapper 를 쓰므로 트랜잭션 롤백 설정(noRollbackFor)은 여기서 확인하지 않는다.
 */
class AuthTokenServiceTest {

	private static final String EMAIL = "bite@example.com";
	private static final String PASSWORD = "bite1234";

	private final FakeAuthMemberMapper memberMapper = new FakeAuthMemberMapper();
	private final FakeAuthRefreshTokenMapper refreshMapper = new FakeAuthRefreshTokenMapper();
	private final Set<Long> sanctionedMembers = new HashSet<>();
	private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);
	private final JwtProperties jwtProperties = jwtProperties();
	private final JwtTokenProvider jwtTokenProvider = new JwtTokenProvider(jwtProperties);

	private AuthTokenService service;

	@BeforeEach
	void setUp() {
		memberMapper.put(member(7L, EMAIL, passwordEncoder.encode(PASSWORD), "ACTIVE"));
		service = new AuthTokenService(memberMapper, refreshMapper, passwordEncoder, jwtTokenProvider, jwtProperties,
			sanctionedMembers::contains, org.mockito.Mockito.mock(CommonStorageFacade.class));
	}

	private AuthTokenResult login() {
		return service.login(request(EMAIL, PASSWORD));
	}

	private AuthLoginRequest request(String email, String password) {
		return AuthLoginRequest.builder().email(email).password(password).build();
	}

	private void assertError(ThrowingCallable call, ErrorCode expected) {
		assertThatThrownBy(call).isInstanceOf(BusinessException.class)
			.satisfies(e -> assertThat(((BusinessException)e).getErrorCode()).isEqualTo(expected));
	}

	@Test
	@DisplayName("AC-AUTH-003-01, 04: 로그인하면 Access Token 과 Refresh Token 을 받고, DB 에는 원문이 아닌 해시만 저장된다")
	void loginIssuesTokensAndStoresOnlyHash() {
		AuthTokenResult result = login();

		assertThat(result.response().expiresIn()).isEqualTo(1800L);
		assertThat(jwtTokenProvider.parseMemberId(result.response().accessToken())).isEqualTo(7L);
		assertThat(result.response().member().memberId()).isEqualTo(7L);
		assertThat(result.response().member().role()).isEqualTo("USER");

		assertThat(refreshMapper.rows).hasSize(1);
		AuthRefreshTokenRow saved = refreshMapper.rows.get(0);
		assertThat(saved.getTokenHash()).isEqualTo(HashUtils.sha256(result.refreshToken()))
			.isNotEqualTo(result.refreshToken())
			.hasSize(64);
		assertThat(saved.getExpiresAt()).isAfter(LocalDateTime.now().plusDays(13));
	}

	@Test
	@DisplayName("AC-AUTH-003-02: 틀린 비밀번호, 없는 이메일, 구글 전용 회원, 탈퇴 회원은 모두 같은 LOGIN_FAILED 를 받는다")
	void loginFailureCasesAllReturnLoginFailed() {
		memberMapper.put(member(8L, "google@example.com", null, "ACTIVE"));
		memberMapper.put(member(9L, "gone@example.com", passwordEncoder.encode(PASSWORD), "WITHDRAWN"));

		assertError(() -> service.login(request(EMAIL, "wrong1234")), AuthErrorCode.LOGIN_FAILED);
		assertError(() -> service.login(request("nobody@example.com", PASSWORD)), AuthErrorCode.LOGIN_FAILED);
		assertError(() -> service.login(request("google@example.com", PASSWORD)), AuthErrorCode.LOGIN_FAILED);
		assertError(() -> service.login(request("gone@example.com", PASSWORD)), AuthErrorCode.LOGIN_FAILED);
		assertThat(refreshMapper.rows).isEmpty();
	}

	@Test
	@DisplayName("AC-AUTH-003-03: 제재 중인 회원은 비밀번호가 맞아도 MEMBER_SANCTIONED 를 받고 Refresh 행이 생기지 않는다")
	void sanctionedMemberCannotLogin() {
		sanctionedMembers.add(7L);

		assertError(this::login, GlobalErrorCode.MEMBER_SANCTIONED);
		assertThat(refreshMapper.rows).isEmpty();
	}

	@Test
	@DisplayName("제재 중이어도 비밀번호가 틀리면 LOGIN_FAILED 를 받아, 제재 사실이 비밀번호 없이 드러나지 않는다")
	void wrongPasswordHidesSanction() {
		sanctionedMembers.add(7L);

		assertError(() -> service.login(request(EMAIL, "wrong1234")), AuthErrorCode.LOGIN_FAILED);
	}

	@Test
	@DisplayName("AC-AUTH-003-05: 두 기기에서 로그인하면 Refresh 행이 2개가 되고 둘 다 재발급에 쓸 수 있다")
	void twoDevicesBothCanRefresh() {
		AuthTokenResult first = login();
		AuthTokenResult second = login();

		assertThat(refreshMapper.rows).hasSize(2);
		assertThat(first.refreshToken()).isNotEqualTo(second.refreshToken());
		assertThat(service.refresh(first.refreshToken()).refreshToken()).isNotNull();
		assertThat(service.refresh(second.refreshToken()).refreshToken()).isNotNull();
	}

	@Test
	@DisplayName("AC-AUTH-004-01: 재발급하면 새 Access·Refresh 를 받고, 사용한 행은 폐기되며 새 행이 추가된다")
	void refreshRotatesToken() {
		AuthTokenResult first = login();

		AuthTokenResult second = service.refresh(first.refreshToken());

		assertThat(second.refreshToken()).isNotEqualTo(first.refreshToken());
		assertThat(jwtTokenProvider.parseMemberId(second.response().accessToken())).isEqualTo(7L);
		assertThat(second.response().expiresIn()).isEqualTo(1800L);
		assertThat(refreshMapper.rows).hasSize(2);
		assertThat(refreshMapper.rows.get(0).getRevokedAt()).isNotNull();
		assertThat(refreshMapper.rows.get(1).getRevokedAt()).isNull();
		assertThat(refreshMapper.rows.get(1).getTokenHash()).isEqualTo(HashUtils.sha256(second.refreshToken()));
	}

	@Test
	@DisplayName("AC-AUTH-004-02: 쿠키 없음, 없는 토큰, 만료된 토큰, 탈퇴 회원은 REFRESH_EXPIRED 를 받는다")
	void refreshFailureCasesReturnRefreshExpired() {
		assertError(() -> service.refresh(null), AuthErrorCode.REFRESH_EXPIRED);
		assertError(() -> service.refresh("   "), AuthErrorCode.REFRESH_EXPIRED);
		assertError(() -> service.refresh("unknown-token"), AuthErrorCode.REFRESH_EXPIRED);

		AuthTokenResult expired = login();
		ReflectionTestUtils.setField(refreshMapper.rows.get(0), "expiresAt", LocalDateTime.now().minusMinutes(1));
		assertError(() -> service.refresh(expired.refreshToken()), AuthErrorCode.REFRESH_EXPIRED);

		AuthTokenResult withdrawn = login();
		ReflectionTestUtils.setField(memberMapper.get(7L), "status", "WITHDRAWN");
		assertError(() -> service.refresh(withdrawn.refreshToken()), AuthErrorCode.REFRESH_EXPIRED);
	}

	@Test
	@DisplayName("AC-AUTH-004-03: 한 번 쓴 Refresh 를 다시 쓰면 REFRESH_EXPIRED 를 받고 그 회원의 다른 Refresh 도 모두 폐기된다")
	void reusedRefreshRevokesAllOfMember() {
		AuthTokenResult otherDevice = login();
		AuthTokenResult device = login();
		AuthTokenResult rotated = service.refresh(device.refreshToken());

		assertError(() -> service.refresh(device.refreshToken()), AuthErrorCode.REFRESH_EXPIRED);

		assertThat(refreshMapper.rows).allSatisfy(row -> assertThat(row.getRevokedAt()).isNotNull());
		assertError(() -> service.refresh(rotated.refreshToken()), AuthErrorCode.REFRESH_EXPIRED);
		assertError(() -> service.refresh(otherDevice.refreshToken()), AuthErrorCode.REFRESH_EXPIRED);
	}

	@Test
	@DisplayName("AC-AUTH-004-04: 제재 중인 회원은 MEMBER_SANCTIONED 를 받고, 사용한 Refresh 는 폐기되며 새 Refresh 는 생기지 않는다")
	void sanctionedMemberCannotRefresh() {
		AuthTokenResult first = login();
		sanctionedMembers.add(7L);

		assertError(() -> service.refresh(first.refreshToken()), GlobalErrorCode.MEMBER_SANCTIONED);

		assertThat(refreshMapper.rows).hasSize(1);
		assertThat(refreshMapper.rows.get(0).getRevokedAt()).isNotNull();
	}

	@Test
	@DisplayName("같은 Refresh 로 동시에 요청하면 먼저 폐기한 요청만 성공하고, 늦은 요청은 REFRESH_EXPIRED 를 받는다")
	void concurrentRefreshOnlyOneSucceeds() {
		AuthTokenResult first = login();
		// 이 요청이 행을 조회한 직후, 다른 요청이 먼저 같은 Refresh 를 폐기한 상황
		refreshMapper.afterFind = () -> refreshMapper.revokeByTokenHash(HashUtils.sha256(first.refreshToken()),
			LocalDateTime.now());

		assertError(() -> service.refresh(first.refreshToken()), AuthErrorCode.REFRESH_EXPIRED);

		assertThat(refreshMapper.rows).hasSize(1);
	}

	@Test
	@DisplayName("AC-AUTH-005-01, 02, 03: 로그아웃하면 이 기기의 Refresh 만 폐기되고, 다른 기기의 Refresh 는 계속 쓸 수 있다")
	void logoutRevokesOnlyThisDevice() {
		AuthTokenResult thisDevice = login();
		AuthTokenResult otherDevice = login();

		service.logout(thisDevice.refreshToken());

		assertThat(refreshMapper.rows.get(0).getRevokedAt()).isNotNull();
		assertThat(refreshMapper.rows.get(1).getRevokedAt()).isNull();
		// 다른 기기는 그대로 재발급할 수 있다
		assertThat(service.refresh(otherDevice.refreshToken()).refreshToken()).isNotNull();
		// 로그아웃한 기기의 Refresh 는 더 쓸 수 없다
		assertError(() -> service.refresh(thisDevice.refreshToken()), AuthErrorCode.REFRESH_EXPIRED);
	}

	@Test
	@DisplayName("AC-AUTH-005-04: 쿠키가 없거나 없는 토큰이거나 이미 로그아웃한 상태여도 로그아웃은 성공한다")
	void logoutIsIdempotent() {
		AuthTokenResult result = login();
		service.logout(result.refreshToken());

		assertThatCode(() -> service.logout(null)).doesNotThrowAnyException();
		assertThatCode(() -> service.logout("  ")).doesNotThrowAnyException();
		assertThatCode(() -> service.logout("unknown-token")).doesNotThrowAnyException();
		assertThatCode(() -> service.logout(result.refreshToken())).doesNotThrowAnyException();
	}
}
