package com.suseong01.bite.domain.auth.service;

import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.auth.dto.AuthMyProfileResponse;
import com.suseong01.bite.domain.auth.dto.AuthMyProfileRow;
import com.suseong01.bite.domain.auth.exception.AuthErrorCode;
import com.suseong01.bite.domain.auth.mapper.AuthMyMapper;
import com.suseong01.bite.global.exception.BusinessException;

import lombok.RequiredArgsConstructor;

/**
 * 내 정보 조회·수정·탈퇴. FUNC-AUTH-008 ~ FUNC-AUTH-011
 * 회원 식별은 항상 Access Token 의 memberId 로만 한다.
 */
@Service
@RequiredArgsConstructor
public class AuthMyService {

	private final AuthMyMapper authMyMapper;

	/** FUNC-AUTH-008: 조회만 하므로 트랜잭션을 걸지 않는다. */
	public AuthMyProfileResponse getProfile(Long memberId) {
		AuthMyProfileRow row = authMyMapper.findProfileById(memberId)
			.orElseThrow(() -> new BusinessException(AuthErrorCode.MEMBER_NOT_FOUND));
		return AuthMyProfileResponse.builder()
			.memberId(row.getId())
			.email(row.getEmail())
			.nickname(row.getNickname())
			.profileImageUrl(toProfileImageUrl(row.getProfileImageKey()))
			.role(row.getRole())
			.hasPassword(row.isHasPassword())
			.hasGoogle(row.isHasGoogle())
			.reviewCount(row.getReviewCount())
			.followerCount(row.getFollowerCount())
			.followingCount(row.getFollowingCount())
			.build();
	}

	/** 사진이 없으면 null. 도메인을 붙이는 설정은 아직 없어서 AuthTokenService 와 같이 key 를 그대로 둔다. */
	private String toProfileImageUrl(String profileImageKey) {
		return profileImageKey;
	}
}
