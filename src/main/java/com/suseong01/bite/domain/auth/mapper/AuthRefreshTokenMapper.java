package com.suseong01.bite.domain.auth.mapper;

import java.time.LocalDateTime;
import java.util.Optional;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.suseong01.bite.domain.auth.dto.AuthRefreshTokenRow;

/**
 * refresh_token 테이블 접근. FUNC-AUTH-003, FUNC-AUTH-004, FUNC-AUTH-005
 */
@Mapper
public interface AuthRefreshTokenMapper {

	/** 새 Refresh 의 해시를 저장한다. 원문은 받지도 저장하지도 않는다. */
	void insertRefreshToken(@Param("memberId") Long memberId, @Param("tokenHash") String tokenHash,
		@Param("expiresAt") LocalDateTime expiresAt);

	/** 해시로 행을 찾는다. 없으면 빈 값. */
	Optional<AuthRefreshTokenRow> findByTokenHash(@Param("tokenHash") String tokenHash);

	/**
	 * 재발급
	 * 한 행을 폐기한다. 아직 폐기 전일 때만 바뀌므로, 반환값(바뀐 행 수)이 0이면 다른 요청이 먼저 폐기한 것이다.
	 */
	int revokeById(@Param("id") Long id, @Param("now") LocalDateTime now);

	/**
	 * 로그아웃
	 * 해시로 찾아 폐기한다. 없거나 이미 폐기됐으면 0.
	 * */
	int revokeByTokenHash(@Param("tokenHash") String tokenHash, @Param("now") LocalDateTime now);

	/**
	 * 탈취 의심
	 * 그 회원의 아직 유효한 Refresh 를 모두 폐기한다.
	 * */
	int revokeAllByMemberId(@Param("memberId") Long memberId, @Param("now") LocalDateTime now);

}
