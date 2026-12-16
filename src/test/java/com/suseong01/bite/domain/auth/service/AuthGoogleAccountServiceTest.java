package com.suseong01.bite.domain.auth.service;

import static com.suseong01.bite.domain.auth.AuthGoogleTestFixtures.*;
import static com.suseong01.bite.domain.auth.AuthTestFixtures.*;
import static org.assertj.core.api.Assertions.*;

import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.suseong01.bite.domain.auth.AuthGoogleTestFixtures.FakeAuthSocialAccountMapper.SavedLink;
import com.suseong01.bite.domain.auth.dto.AuthMemberRow;
import com.suseong01.bite.domain.auth.exception.AuthErrorCode;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.ErrorCode;

/**
 * FUNC-AUTH-006 구글 로그인(회원 정하기), FUNC-AUTH-007 계정 통합의 수용 기준.
 * DB 대신 가짜 Mapper 를 쓰므로 한 트랜잭션 롤백은 여기서 확인하지 않는다.
 */
class AuthGoogleAccountServiceTest {

	private static final String SUB = "google-sub-1";
	private static final String EMAIL = "bite@example.com";

	private final FakeAuthGoogleMemberMapper memberMapper = new FakeAuthGoogleMemberMapper();
	private final FakeAuthSocialAccountMapper socialMapper = new FakeAuthSocialAccountMapper();
	private final AuthGoogleAccountService service = new AuthGoogleAccountService(memberMapper, socialMapper);

	private void assertError(ThrowingCallable call, ErrorCode expected) {
		assertThatThrownBy(call).isInstanceOf(BusinessException.class)
			.satisfies(e -> assertThat(((BusinessException)e).getErrorCode()).isEqualTo(expected));
	}

	@Test
	@DisplayName("AC-AUTH-006-01: 처음 오는 구글 계정이면 비밀번호 없는 회원과 social_account 가 함께 생긴다")
	void newGoogleAccountCreatesMemberAndLink() {
		AuthMemberRow result = service.findOrCreateMember(profile(SUB, "New@Example.com", true, "구글이름"));

		assertThat(result.getId()).isNotNull();
		assertThat(result.getEmail()).isEqualTo("new@example.com");
		assertThat(result.getPasswordHash()).isNull();
		assertThat(result.getNickname()).isEqualTo("구글이름");
		assertThat(result.getRole()).isEqualTo("USER");
		assertThat(result.getStatus()).isEqualTo("ACTIVE");
		assertThat(result.getProfileImageKey()).isNull();
		assertThat(socialMapper.links).containsExactly(new SavedLink(result.getId(), "GOOGLE", SUB));
	}

	@Test
	@DisplayName("AC-AUTH-006-02: 이미 연결된 구글 계정은 새 회원을 만들지 않고 같은 회원으로 로그인된다(이메일이 바뀌어도 sub 로 찾는다)")
	void linkedAccountLogsIntoSameMember() {
		memberMapper.put(member(7L, EMAIL, "hash", "ACTIVE"));
		socialMapper.links.add(new SavedLink(7L, "GOOGLE", SUB));

		AuthMemberRow result = service.findOrCreateMember(profile(SUB, "changed@example.com", true, "아무이름"));

		assertThat(result.getId()).isEqualTo(7L);
		assertThat(memberMapper.all()).hasSize(1);
		assertThat(socialMapper.links).hasSize(1);
	}

	@Test
	@DisplayName("AC-AUTH-007-01, 02: 같은 이메일(인증됨)의 자체 회원에는 연결만 추가되고, 닉네임·비밀번호는 그대로다")
	void verifiedSameEmailIsLinkedWithoutChangingMember() {
		memberMapper.put(member(7L, EMAIL, "hash", "ACTIVE"));

		AuthMemberRow result = service.findOrCreateMember(profile(SUB, "Bite@Example.com", true, "구글이름"));

		assertThat(result.getId()).isEqualTo(7L);
		assertThat(result.getPasswordHash()).isEqualTo("hash");
		assertThat(result.getNickname()).isEqualTo("닉네임7");
		assertThat(memberMapper.all()).hasSize(1);
		assertThat(socialMapper.links).containsExactly(new SavedLink(7L, "GOOGLE", SUB));
	}

	@Test
	@DisplayName("AC-AUTH-007-03: 구글 이메일이 미인증이면 GOOGLE_EMAIL_NOT_VERIFIED 로 끝나고 회원·연결이 생기지 않는다")
	void unverifiedEmailDoesNotLinkOrCreate() {
		memberMapper.put(member(7L, EMAIL, "hash", "ACTIVE"));

		assertError(() -> service.findOrCreateMember(profile(SUB, EMAIL, false, "구글이름")),
			AuthErrorCode.GOOGLE_EMAIL_NOT_VERIFIED);

		assertThat(memberMapper.all()).hasSize(1);
		assertThat(socialMapper.links).isEmpty();
	}

	@Test
	@DisplayName("AC-AUTH-007-04: 이미 다른 구글 계정이 연결된 회원에는 두 번째 구글 계정을 연결하지 않는다")
	void secondGoogleAccountIsRejected() {
		memberMapper.put(member(7L, EMAIL, "hash", "ACTIVE"));
		socialMapper.links.add(new SavedLink(7L, "GOOGLE", "other-sub"));

		assertError(() -> service.findOrCreateMember(profile(SUB, EMAIL, true, "구글이름")),
			AuthErrorCode.GOOGLE_AUTH_FAILED);

		assertThat(socialMapper.links).containsExactly(new SavedLink(7L, "GOOGLE", "other-sub"));
	}

	@Test
	@DisplayName("탈퇴한 회원은 통합 대상이 아니다: 같은 이메일이어도 새 회원이 만들어진다")
	void withdrawnMemberIsNotLinked() {
		memberMapper.put(member(9L, EMAIL, "hash", "WITHDRAWN"));

		AuthMemberRow result = service.findOrCreateMember(profile(SUB, EMAIL, true, "구글이름"));

		assertThat(result.getId()).isNotEqualTo(9L);
		assertThat(socialMapper.links).containsExactly(new SavedLink(result.getId(), "GOOGLE", SUB));
	}

	@Test
	@DisplayName("AC-AUTH-006-07: 자동 닉네임이 겹치면 뒤에 숫자 4자리를 붙여 가입이 실패하지 않는다")
	void duplicateNicknameGetsFourDigitSuffix() {
		memberMapper.put(member(7L, "other@example.com", "hash", "ACTIVE"));

		AuthMemberRow result = service.findOrCreateMember(profile(SUB, EMAIL, true, "닉네임7"));

		assertThat(result.getNickname()).matches("닉네임7\\d{4}");
	}

	@Test
	@DisplayName("닉네임은 30자를 넘지 않는다: 긴 이름은 30자로 자르고, 겹치면 26자 + 숫자 4자리가 된다")
	void longNameIsCutTo30Characters() {
		String longName = "가".repeat(40);

		AuthMemberRow first = service.findOrCreateMember(profile("sub-a", "a@example.com", true, longName));
		AuthMemberRow second = service.findOrCreateMember(profile("sub-b", "b@example.com", true, longName));

		assertThat(first.getNickname()).isEqualTo("가".repeat(30));
		assertThat(second.getNickname()).matches("가{26}\\d{4}");
	}

	@Test
	@DisplayName("구글 이름이 비었거나 2자 미만이면 기본 닉네임 bite 를 쓴다")
	void blankOrShortNameFallsBackToDefault() {
		AuthMemberRow blank = service.findOrCreateMember(profile("sub-a", "a@example.com", true, "  "));
		AuthMemberRow oneChar = service.findOrCreateMember(profile("sub-b", "b@example.com", true, "가"));
		AuthMemberRow nullName = service.findOrCreateMember(profile("sub-c", "c@example.com", true, null));

		assertThat(blank.getNickname()).isEqualTo("bite");
		assertThat(oneChar.getNickname()).matches("bite\\d{4}");
		assertThat(nullName.getNickname()).matches("bite\\d{4}");
	}

	@Test
	@DisplayName("구글이 sub 나 이메일을 주지 않으면 GOOGLE_AUTH_FAILED 이고 아무것도 저장하지 않는다")
	void missingSubOrEmailFails() {
		assertError(() -> service.findOrCreateMember(profile(null, EMAIL, true, "이름")),
			AuthErrorCode.GOOGLE_AUTH_FAILED);
		assertError(() -> service.findOrCreateMember(profile(SUB, " ", true, "이름")), AuthErrorCode.GOOGLE_AUTH_FAILED);

		assertThat(memberMapper.all()).isEmpty();
		assertThat(socialMapper.links).isEmpty();
	}

	@Test
	@DisplayName("구글 이름이 탈퇴회원_ 로 시작하면 탈퇴 익명 닉네임과 겹치지 않게 기본 닉네임을 쓴다")
	void withdrawnPrefixNameFallsBackToDefault() {
		AuthMemberRow result = service.findOrCreateMember(profile(SUB, EMAIL, true, "탈퇴회원_3"));

		assertThat(result.getNickname()).isEqualTo("bite");
	}

	@Test
	@DisplayName("이모지가 30자 경계에 걸려도 글자가 깨지지 않게 그 글자는 뺀다")
	void truncateDoesNotSplitSurrogatePair() {
		String name = "가".repeat(29) + "😀";

		AuthMemberRow result = service.findOrCreateMember(profile(SUB, EMAIL, true, name));

		assertThat(result.getNickname()).isEqualTo("가".repeat(29));
	}

	@Test
	@DisplayName("같은 이메일 회원이 없으면 구글 이메일이 미인증이어도 가입된다(명세가 정하지 않아 지금은 허용)")
	void unverifiedEmailWithoutExistingMemberStillSignsUp() {
		AuthMemberRow result = service.findOrCreateMember(profile(SUB, EMAIL, false, "구글이름"));

		assertThat(result.getId()).isNotNull();
		assertThat(socialMapper.links).hasSize(1);
	}
}
