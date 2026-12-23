package com.suseong01.bite.domain.auth.mapper;

import java.util.Optional;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.suseong01.bite.domain.auth.dto.AuthMyCredentialRow;
import com.suseong01.bite.domain.auth.dto.AuthMyProfileRow;

/**
 * 내 정보·수정·탈퇴용 member 접근. FUNC-AUTH-008 ~ FUNC-AUTH-011
 */
@Mapper
public interface AuthMyMapper {

	/** FUNC-AUTH-008: ACTIVE 회원의 프로필과 개수를 한 번에 읽는다. 없거나 탈퇴했으면 빈 값. */
	Optional<AuthMyProfileRow> findProfileById(@Param("memberId") Long memberId);

	/** FUNC-AUTH-009: ACTIVE 회원의 현재 닉네임. 없거나 탈퇴했으면 빈 값. */
	Optional<String> findNicknameById(@Param("memberId") Long memberId);

	/** FUNC-AUTH-009: 다른 회원이 이 닉네임을 쓰고 있으면 true. 내 것은 세지 않는다. */
	boolean existsNicknameOfOthers(@Param("nickname") String nickname, @Param("memberId") Long memberId);

	/** FUNC-AUTH-009: 닉네임을 바꾼다. 바뀐 행 수를 돌려주며, 0이면 그 사이 탈퇴한 회원이다. */
	int updateNickname(@Param("memberId") Long memberId, @Param("nickname") String nickname);

	/** FUNC-AUTH-009, FUNC-AUTH-010: ACTIVE 회원의 비밀번호 해시를 읽는다. 없거나 탈퇴했으면 빈 값. */
	Optional<AuthMyCredentialRow> findCredentialById(@Param("memberId") Long memberId);

	/**
	 * 비밀번호 해시를 바꾼다. 읽어 둔 해시(expectedHash, 최초 설정이면 null)와 지금 값이 같을 때만 바뀐다.
	 * 반환값이 0이면 그 사이 다른 요청이 먼저 바꿨거나 탈퇴한 것이다.
	 */
	int updatePasswordHash(@Param("memberId") Long memberId, @Param("expectedHash") String expectedHash,
		@Param("newHash") String newHash);

	/**
	 * FUNC-AUTH-011: 탈퇴 처리. 상태를 WITHDRAWN 으로 바꾸고 이메일·닉네임을 익명 값으로, 비밀번호·프로필 사진 키를 비운다.
	 * 반환값이 0이면 그 사이 이미 탈퇴했거나 없는 회원이다.
	 */
	int withdrawMember(@Param("memberId") Long memberId);

	/** FUNC-AUTH-013: 프로필 사진 키를 읽고 행을 잠근다. 사진이 없거나 ACTIVE 회원이 아니면 빈 값. */
	Optional<String> findProfileImageKeyForUpdate(@Param("memberId") Long memberId);

	/** FUNC-AUTH-013: ACTIVE 회원의 프로필 사진 키를 바꾼다(null 이면 삭제). 0이면 탈퇴했거나 없는 회원이다. */
	int updateProfileImageKey(@Param("memberId") Long memberId, @Param("profileImageKey") String profileImageKey);

	/** FUNC-AUTH-011: 구글 연결 행을 지운다(같은 구글 계정으로 다시 가입할 수 있게). */
	int deleteSocialAccountsByMemberId(@Param("memberId") Long memberId);

	/** FUNC-AUTH-011: 이 회원의 Refresh 행을 모두 지운다(폐기 표시가 아니라 삭제). */
	int deleteRefreshTokensByMemberId(@Param("memberId") Long memberId);
}
