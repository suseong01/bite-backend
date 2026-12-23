package com.suseong01.bite.domain.auth.service;

import java.util.Optional;

import org.springframework.stereotype.Component;

import com.suseong01.bite.domain.auth.mapper.AuthMemberMapper;
import com.suseong01.bite.global.security.LoginMember;
import com.suseong01.bite.global.security.LoginMemberLoader;

import lombok.RequiredArgsConstructor;

/**
 * DB 의 member 로 인증 필터의 회원 확인을 구현한다. 권한은 토큰이 아니라 여기서 읽은 DB 값이다.
 * FUNC-AUTH-012
 */
@Component
@RequiredArgsConstructor
public class AuthLoginMemberLoader implements LoginMemberLoader {

	private final AuthMemberMapper authMemberMapper;

	@Override
	public Optional<LoginMember> loadActive(Long memberId) {
		return authMemberMapper.findById(memberId)
			.filter(member -> "ACTIVE".equals(member.getStatus()))
			.map(member -> new LoginMember(member.getId(), member.getRole()));
	}

}
