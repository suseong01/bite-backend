package com.suseong01.bite.domain.auth.facade;

import org.springframework.stereotype.Component;

import com.suseong01.bite.domain.auth.service.AuthMemberService;

import lombok.RequiredArgsConstructor;

/**
 * 다른 도메인(follow, review)이 쓰는 auth 도메인의 공개 진입점. FUNC-FOLLOW-001
 */
@Component
@RequiredArgsConstructor
public class AuthFacade {

	private final AuthMemberService authMemberService;

	/** 있고 탈퇴하지 않은 회원이면 true */
	public boolean isActiveMember(Long memberId) {
		return authMemberService.isActiveMember(memberId);
	}
}
