package com.suseong01.bite.domain.auth.service;

import static com.suseong01.bite.domain.auth.AuthGoogleTestFixtures.*;
import static com.suseong01.bite.domain.auth.AuthTestFixtures.*;
import static org.assertj.core.api.Assertions.*;

import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.suseong01.bite.domain.auth.AuthGoogleTestFixtures.FakeAuthSocialAccountMapper.SavedLink;
import com.suseong01.bite.domain.auth.dto.AuthReauthTokenResponse;
import com.suseong01.bite.domain.auth.exception.AuthErrorCode;
import com.suseong01.bite.global.exception.BusinessException;

/**
 * FUNC-AUTH-011 구글 재인증 토큰 교환(API-AUTH-013)의 수용 기준.
 */
class AuthReauthServiceTest {

	private static final Long ID = 7L;
	private static final String SUB = "google-sub-1";

	private final FakeAuthSocialAccountMapper socialMapper = new FakeAuthSocialAccountMapper();
	private final AuthReauthTokenProvider provider = new AuthReauthTokenProvider(jwtProperties());
	private final AuthReauthService service = new AuthReauthService(provider, socialMapper);

	private void assertReauthRequired(ThrowingCallable call) {
		assertThatThrownBy(call).isInstanceOf(BusinessException.class)
			.satisfies(e -> assertThat(((BusinessException)e).getErrorCode()).isEqualTo(AuthErrorCode.REAUTH_REQUIRED));
	}

	@Test
	@DisplayName("본인 구글 계정으로 재인증한 쿠키면 탈퇴용 토큰(회원 ID 담김, 300초)을 준다")
	void ownGoogleAccountGetsToken() {
		socialMapper.links.add(new SavedLink(ID, "GOOGLE", SUB));

		AuthReauthTokenResponse response = service.issueWithdrawToken(ID, provider.createCookieValue(SUB));

		assertThat(response.expiresIn()).isEqualTo(300L);
		assertThat(provider.parseWithdrawToken(response.reauthToken())).isEqualTo(ID);
	}

	@Test
	@DisplayName("AC-AUTH-011-03: 다른 사람의 구글 계정으로 재인증하면 REAUTH_REQUIRED")
	void otherPersonsGoogleAccountIsRejected() {
		socialMapper.links.add(new SavedLink(99L, "GOOGLE", SUB));

		assertReauthRequired(() -> service.issueWithdrawToken(ID, provider.createCookieValue(SUB)));
	}

	@Test
	@DisplayName("연결된 회원이 없는 구글 계정이면 REAUTH_REQUIRED")
	void unlinkedGoogleAccountIsRejected() {
		assertReauthRequired(() -> service.issueWithdrawToken(ID, provider.createCookieValue("unknown-sub")));
	}

	@Test
	@DisplayName("쿠키가 없거나 위조됐으면 REAUTH_REQUIRED")
	void missingOrForgedCookieIsRejected() {
		assertReauthRequired(() -> service.issueWithdrawToken(ID, null));
		assertReauthRequired(() -> service.issueWithdrawToken(ID, "forged"));
	}
}
