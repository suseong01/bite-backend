package com.suseong01.bite.domain.auth.mapper;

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
}
