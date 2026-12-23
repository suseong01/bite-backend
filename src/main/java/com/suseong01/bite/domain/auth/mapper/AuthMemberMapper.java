package com.suseong01.bite.domain.auth.mapper;

import java.util.Optional;

import org.apache.ibatis.annotations.Mapper;

import com.suseong01.bite.domain.auth.dto.AuthMemberRow;

/**
 * member 테이블 접근. FUNC-AUTH-001, FUNC-AUTH-002
 */
@Mapper
public interface AuthMemberMapper {

	boolean existsByEmail(String email);

	boolean existsByNickname(String nickname);

	/** 저장 후 생성된 id 는 member 객체의 id 에 채워진다. */
	void insertMember(AuthMemberRow member);

	/** FUNC-AUTH-012: 인증 필터가 회원 상태·권한을 확인한다. 없는 회원이면 빈 값. */
	Optional<AuthMemberRow> findById(Long id);

	/** FUNC-AUTH-003: 로그인용. 이메일로 회원을 찾는다. 비밀번호 해시를 포함한다. 없으면 빈 값. */
	Optional<AuthMemberRow> findByEmail(String email);
}
