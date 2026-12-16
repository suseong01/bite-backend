package com.suseong01.bite.domain.auth.service;

import java.time.LocalDateTime;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.auth.dto.AuthGoogleProfile;
import com.suseong01.bite.domain.auth.dto.AuthMemberRow;
import com.suseong01.bite.domain.auth.exception.AuthErrorCode;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalErrorCode;
import com.suseong01.bite.global.security.MemberSanctionChecker;

import lombok.RequiredArgsConstructor;

/**
 * 구글 로그인 한 번을 처리한다: 회원 정하기(로그인·통합·가입) → 제재 확인 → Refresh 발급. FUNC-AUTH-006, FUNC-AUTH-007
 * 이 클래스에는 트랜잭션을 걸지 않는다. 회원 정하기는 AuthGoogleAccountService 의 트랜잭션에서 끝나고(제재 중이어도
 * 구글 연결은 남아야 하므로), 그 뒤에 제재를 확인하기 때문이다. 토큰·구글 정보는 로그에 남기지 않는다.
 */
@Service
@RequiredArgsConstructor
public class AuthGoogleLoginService {

	private final AuthGoogleAccountService authGoogleAccountService;
	private final AuthTokenService authTokenService;
	private final MemberSanctionChecker memberSanctionChecker;

	/**
	 * 구글 프로필로 로그인시키고 쿠키에 심을 Refresh Token 원문을 돌려준다.
	 * 제재 중이면 Refresh 를 만들지 않고 MEMBER_SANCTIONED 로 끝낸다.
	 */
	public String login(AuthGoogleProfile profile) {
		AuthMemberRow member = findOrCreateMember(profile);

		if (memberSanctionChecker.isSanctioned(member.getId())) {
			throw new BusinessException(GlobalErrorCode.MEMBER_SANCTIONED);
		}

		// Access Token 은 화면이 재발급(API-AUTH-005)으로 받으므로 여기서는 Refresh 만 쓴다.
		return authTokenService.issueTokens(member, LocalDateTime.now()).refreshToken();
	}

	/**
	 * 같은 구글 계정으로 요청이 동시에 두 개 오면, 하나가 저장하는 사이 다른 하나는 UNIQUE 위반으로 실패한다.
	 * 이때 한 번만 처음부터 다시 하면, 먼저 끝난 쪽이 저장한 연결을 찾아 같은 회원으로 로그인한다. (AC-AUTH-007-05)
	 * 예외 메시지에는 구글 번호가 들어 있어서 로그에 찍지 않는다.
	 */
	private AuthMemberRow findOrCreateMember(AuthGoogleProfile profile) {
		try {
			return authGoogleAccountService.findOrCreateMember(profile);
		} catch (DuplicateKeyException firstFailure) {
			try {
				return authGoogleAccountService.findOrCreateMember(profile);
			} catch (DuplicateKeyException secondFailure) {
				throw new BusinessException(AuthErrorCode.GOOGLE_AUTH_FAILED);
			}
		}
	}
}
