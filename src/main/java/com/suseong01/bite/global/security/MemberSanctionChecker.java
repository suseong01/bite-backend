package com.suseong01.bite.global.security;

/**
 * 회원이 지금 제재 중인지 확인하는 약속. auth 는 다른 도메인을 호출하지 못하므로
 * 인터페이스만 global 에 두고 구현은 제재 데이터를 가진 admin 도메인이 한다.
 * FUNC-AUTH-003, FUNC-AUTH-004
 */
public interface MemberSanctionChecker {

	/**
	 * 지금 제재 기간 중이면 true. 제재 기록이 없거나, 기간이 지났거나, 관리자가 해제했으면 false.
	 */
	boolean isSanctioned(Long memberId);

}
