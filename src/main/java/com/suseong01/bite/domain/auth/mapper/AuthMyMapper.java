package com.suseong01.bite.domain.auth.mapper;

import java.util.Optional;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.suseong01.bite.domain.auth.dto.AuthMyProfileRow;

/**
 * 내 정보·수정·탈퇴용 member 접근. FUNC-AUTH-008 ~ FUNC-AUTH-011
 */
@Mapper
public interface AuthMyMapper {

	/** FUNC-AUTH-008: ACTIVE 회원의 프로필과 개수를 한 번에 읽는다. 없거나 탈퇴했으면 빈 값. */
	Optional<AuthMyProfileRow> findProfileById(@Param("memberId") Long memberId);
}
