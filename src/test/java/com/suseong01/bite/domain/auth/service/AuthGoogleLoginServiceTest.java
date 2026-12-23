package com.suseong01.bite.domain.auth.service;

import static com.suseong01.bite.domain.auth.AuthGoogleTestFixtures.*;
import static com.suseong01.bite.domain.auth.AuthTestFixtures.*;
import static org.assertj.core.api.Assertions.*;

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import com.suseong01.bite.domain.common.facade.CommonStorageFacade;
import com.suseong01.bite.domain.auth.AuthGoogleTestFixtures.FakeAuthSocialAccountMapper.SavedLink;
import com.suseong01.bite.domain.auth.dto.AuthGoogleProfile;
import com.suseong01.bite.domain.auth.dto.AuthMemberRow;
import com.suseong01.bite.domain.auth.exception.AuthErrorCode;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.ErrorCode;
import com.suseong01.bite.global.exception.GlobalErrorCode;
import com.suseong01.bite.global.security.JwtProperties;
import com.suseong01.bite.global.security.JwtTokenProvider;

/**
 * FUNC-AUTH-006 구글 로그인(제재 확인·Refresh 발급), FUNC-AUTH-007 동시 요청 재시도의 수용 기준.
 * DB 대신 가짜 Mapper 를 쓰므로 한 트랜잭션 롤백은 여기서 확인하지 않는다.
 */
class AuthGoogleLoginServiceTest {

	private static final String SUB = "google-sub-1";
	private static final String EMAIL = "bite@example.com";

	private final FakeAuthGoogleMemberMapper memberMapper = new FakeAuthGoogleMemberMapper();
	private final FakeAuthSocialAccountMapper socialMapper = new FakeAuthSocialAccountMapper();
	private final FakeAuthRefreshTokenMapper refreshMapper = new FakeAuthRefreshTokenMapper();
	private final Set<Long> sanctionedMembers = new HashSet<>();
	private final JwtProperties jwtProperties = jwtProperties();
	private final AuthTokenService tokenService = new AuthTokenService(new FakeAuthMemberMapper(), refreshMapper,
		new BCryptPasswordEncoder(4), new JwtTokenProvider(jwtProperties), jwtProperties, sanctionedMembers::contains,
		org.mockito.Mockito.mock(CommonStorageFacade.class));
	private final AuthGoogleAccountService accountService = new AuthGoogleAccountService(memberMapper, socialMapper);

	private void assertError(ThrowingCallable call, ErrorCode expected) {
		assertThatThrownBy(call).isInstanceOf(BusinessException.class)
			.satisfies(e -> assertThat(((BusinessException)e).getErrorCode()).isEqualTo(expected));
	}

	@Test
	@DisplayName("AC-AUTH-006-01: 처음 오는 구글 계정은 가입되고 Refresh 가 한 개 발급된다")
	void newGoogleAccountGetsRefresh() {
		AuthGoogleLoginService service = new AuthGoogleLoginService(accountService, tokenService, sanctionedMembers::contains);

		String refreshToken = service.login(profile(SUB, EMAIL, true, "구글이름"));

		assertThat(refreshToken).isNotBlank();
		assertThat(memberMapper.all()).hasSize(1);
		assertThat(refreshMapper.rows).hasSize(1);
	}

	@Test
	@DisplayName("AC-AUTH-006-06: 제재 중인 회원은 MEMBER_SANCTIONED 이고 Refresh 가 생기지 않지만, 구글 연결은 남는다")
	void sanctionedMemberGetsNoRefreshButLinkRemains() {
		memberMapper.put(member(7L, EMAIL, "hash", "ACTIVE"));
		sanctionedMembers.add(7L);
		AuthGoogleLoginService service = new AuthGoogleLoginService(accountService, tokenService, sanctionedMembers::contains);

		assertError(() -> service.login(profile(SUB, EMAIL, true, "구글이름")), GlobalErrorCode.MEMBER_SANCTIONED);

		assertThat(refreshMapper.rows).isEmpty();
		assertThat(socialMapper.links).containsExactly(new SavedLink(7L, "GOOGLE", SUB));
	}

	@Test
	@DisplayName("AC-AUTH-007-05: 동시 요청으로 UNIQUE 위반이 나면 한 번 다시 시도해 연결된 같은 회원으로 로그인한다")
	void duplicateKeyIsRetriedOnce() {
		AtomicInteger calls = new AtomicInteger();
		AuthGoogleAccountService racing = new AuthGoogleAccountService(memberMapper, socialMapper) {
			@Override
			public AuthMemberRow findOrCreateMember(AuthGoogleProfile profile) {
				if (calls.getAndIncrement() == 0) {
					// 다른 요청이 먼저 가입을 끝낸 상황
					super.findOrCreateMember(profile);
					throw new DuplicateKeyException("duplicate");
				}
				return super.findOrCreateMember(profile);
			}
		};
		AuthGoogleLoginService service = new AuthGoogleLoginService(racing, tokenService, sanctionedMembers::contains);

		String refreshToken = service.login(profile(SUB, EMAIL, true, "구글이름"));

		assertThat(refreshToken).isNotBlank();
		assertThat(calls.get()).isEqualTo(2);
		assertThat(memberMapper.all()).hasSize(1);
		assertThat(socialMapper.links).hasSize(1);
	}

	@Test
	@DisplayName("재시도해도 UNIQUE 위반이면 GOOGLE_AUTH_FAILED 로 끝난다")
	void duplicateKeyTwiceFails() {
		AuthGoogleAccountService alwaysFailing = new AuthGoogleAccountService(memberMapper, socialMapper) {
			@Override
			public AuthMemberRow findOrCreateMember(AuthGoogleProfile profile) {
				throw new DuplicateKeyException("duplicate");
			}
		};
		AuthGoogleLoginService service = new AuthGoogleLoginService(alwaysFailing, tokenService,
			sanctionedMembers::contains);

		assertError(() -> service.login(profile(SUB, EMAIL, true, "구글이름")), AuthErrorCode.GOOGLE_AUTH_FAILED);
		assertThat(refreshMapper.rows).isEmpty();
	}
}
