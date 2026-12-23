package com.suseong01.bite.global.security;

import java.util.Optional;

/**
 * 인증 필터가 회원 상태를 확인할 때 쓰는 약속. global 은 도메인을 참조하지 못하므로
 * 인터페이스만 두고 구현은 auth 도메인이 한다.
 * FUNC-AUTH-012
 */
public interface LoginMemberLoader {

	/**
	 * ACTIVE 회원이면 반환하고, 없거나 탈퇴한 회원이면 빈 값을 반환한다.
	 */
	Optional<LoginMember> loadActive(Long memberId);

}
