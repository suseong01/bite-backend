package com.suseong01.bite.domain.follow.service;

import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.auth.facade.AuthFacade;
import com.suseong01.bite.domain.follow.exception.FollowErrorCode;
import com.suseong01.bite.domain.follow.mapper.FollowMapper;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalErrorCode;

import lombok.RequiredArgsConstructor;

/**
 * 팔로우·언팔로우. 둘 다 멱등이다. FUNC-FOLLOW-001
 */
@Service
@RequiredArgsConstructor
public class FollowService {

	private final AuthFacade authFacade;
	private final FollowMapper followMapper;

	/**
	 * @throws BusinessException 본인은 {@code SELF_FOLLOW}, 없거나 탈퇴한 회원은 {@code MEMBER_NOT_FOUND}
	 */
	public void follow(Long myId, Long targetId) {
		requirePositive(targetId);
		if (myId.equals(targetId)) {
			throw new BusinessException(FollowErrorCode.SELF_FOLLOW);
		}
		if (!authFacade.isActiveMember(targetId)) {
			throw new BusinessException(FollowErrorCode.MEMBER_NOT_FOUND);
		}
		followMapper.insertIgnore(myId, targetId);
	}

	/** 대상의 상태를 확인하지 않는다. 지울 행이 없어도 성공이다 */
	public void unfollow(Long myId, Long targetId) {
		requirePositive(targetId);
		followMapper.delete(myId, targetId);
	}

	private void requirePositive(Long memberId) {
		if (memberId < 1) {
			throw new BusinessException(GlobalErrorCode.INVALID_INPUT);
		}
	}
}
