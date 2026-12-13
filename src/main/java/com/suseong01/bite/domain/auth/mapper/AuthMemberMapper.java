package com.suseong01.bite.domain.auth.mapper;

import org.apache.ibatis.annotations.Mapper;

import com.suseong01.bite.domain.auth.dto.AuthMemberRow;

@Mapper
public interface AuthMemberMapper {

	boolean existsByEmail(String email);

	boolean existsByNickname(String nickname);

	void insertMember(AuthMemberRow member);
}
