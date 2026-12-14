package com.suseong01.bite.domain.auth.mapper;

import java.util.Optional;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * social_account 테이블 접근. FUNC-AUTH-006, FUNC-AUTH-007
 * provider 는 지금 "GOOGLE" 하나다.
 */
@Mapper
public interface AuthSocialAccountMapper {

	/** FUNC-AUTH-006: 제공자의 사용자 id(구글 sub)로 연결된 회원 id 를 찾는다. 없으면 빈 값. */
	Optional<Long> findMemberIdByProviderUser(@Param("provider") String provider,
		@Param("providerUserId") String providerUserId);

	/** FUNC-AUTH-007: 이 회원에 이 제공자의 계정이 이미 연결되어 있으면 true. */
	boolean existsByMemberIdAndProvider(@Param("memberId") Long memberId, @Param("provider") String provider);

	/**
	 * FUNC-AUTH-006, FUNC-AUTH-007: 연결을 저장한다.
	 * 같은 (provider, providerUserId) 가 이미 있거나 이 회원에 이 제공자가 이미 있으면
	 * UNIQUE 위반으로 DuplicateKeyException 이 난다. 동시 요청 처리는 호출하는 서비스가 한다.
	 */
	void insertSocialAccount(@Param("memberId") Long memberId, @Param("provider") String provider,
		@Param("providerUserId") String providerUserId);
}
