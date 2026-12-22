package com.suseong01.bite.domain.auth.service;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.suseong01.bite.domain.auth.exception.AuthErrorCode;
import com.suseong01.bite.domain.auth.mapper.AuthMyMapper;
import com.suseong01.bite.global.exception.BusinessException;

import lombok.RequiredArgsConstructor;

/**
 * 프로필 사진 키 갱신 트랜잭션. S3 호출이 트랜잭션 안에 들어가지 않게 따로 둔다. FUNC-AUTH-013
 */
@Component
@RequiredArgsConstructor
public class AuthProfileImageWriter {

	private final AuthMyMapper authMyMapper;

	/**
	 * 키를 바꾸고(null 이면 삭제) 예전 키를 돌려준다. 없었으면 null.
	 * 행을 잠그고 읽으므로 동시에 바꿔도 각 요청이 자기가 덮어쓴 키를 받는다.
	 */
	@Transactional
	public String replaceKey(Long memberId, String newKey) {
		String oldKey = authMyMapper.findProfileImageKeyForUpdate(memberId).orElse(null);
		if (authMyMapper.updateProfileImageKey(memberId, newKey) == 0) {
			throw new BusinessException(AuthErrorCode.MEMBER_NOT_FOUND);
		}
		return oldKey;
	}
}
