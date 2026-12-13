package com.suseong01.bite.domain.admin.service;

import java.time.LocalDateTime;

import org.springframework.stereotype.Component;

import com.suseong01.bite.domain.admin.mapper.AdminSanctionMapper;
import com.suseong01.bite.global.security.MemberSanctionChecker;

import lombok.RequiredArgsConstructor;

/**
 * member_sanction 으로 제재 여부 확인을 구현한다. 제재 데이터는 admin 소유이고,
 * auth 는 이 클래스가 아니라 global 의 MemberSanctionChecker 만 안다.
 * FUNC-AUTH-003, FUNC-AUTH-004
 */
@Component
@RequiredArgsConstructor
public class AdminMemberSanctionChecker implements MemberSanctionChecker {

	private final AdminSanctionMapper adminSanctionMapper;

	@Override
	public boolean isSanctioned(Long memberId) {
		return adminSanctionMapper.existsActiveSanction(memberId, LocalDateTime.now());
	}

}
