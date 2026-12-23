package com.suseong01.bite.domain.follow.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.suseong01.bite.domain.follow.dto.FollowMemberResponse;
import com.suseong01.bite.domain.follow.dto.FollowProfileResponse;
import com.suseong01.bite.domain.follow.service.FollowQueryService;
import com.suseong01.bite.domain.follow.service.FollowService;
import com.suseong01.bite.global.response.ApiResponse;
import com.suseong01.bite.global.response.PageResponse;
import com.suseong01.bite.global.security.LoginMember;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * 팔로우·목록·검색·리뷰어 프로필 API. FUNC-FOLLOW-001, 002, 003, 005, API-FOLLOW-001~006
 */
@Tag(name = "Follow")
@RestController
@RequiredArgsConstructor
public class FollowController {

	private final FollowService followService;
	private final FollowQueryService followQueryService;

	/** API-FOLLOW-001 */
	@Operation(summary = "팔로우")
	@PutMapping("/api/me/followings/{memberId}")
	public ApiResponse<Void> follow(@AuthenticationPrincipal LoginMember loginMember, @PathVariable Long memberId) {
		followService.follow(loginMember.memberId(), memberId);
		return ApiResponse.ok();
	}

	/** API-FOLLOW-002 */
	@Operation(summary = "언팔로우")
	@DeleteMapping("/api/me/followings/{memberId}")
	public ApiResponse<Void> unfollow(@AuthenticationPrincipal LoginMember loginMember, @PathVariable Long memberId) {
		followService.unfollow(loginMember.memberId(), memberId);
		return ApiResponse.ok();
	}

	/** API-FOLLOW-003 */
	@Operation(summary = "팔로워 목록")
	@GetMapping("/api/members/{memberId}/followers")
	public ApiResponse<PageResponse<FollowMemberResponse>> followers(
		@AuthenticationPrincipal LoginMember loginMember, @PathVariable Long memberId,
		@RequestParam(required = false) Integer page, @RequestParam(required = false) Integer size) {
		return ApiResponse.ok(followQueryService.followers(loginMember.memberId(), memberId, page, size));
	}

	/** API-FOLLOW-004 */
	@Operation(summary = "팔로잉 목록")
	@GetMapping("/api/members/{memberId}/followings")
	public ApiResponse<PageResponse<FollowMemberResponse>> followings(
		@AuthenticationPrincipal LoginMember loginMember, @PathVariable Long memberId,
		@RequestParam(required = false) Integer page, @RequestParam(required = false) Integer size) {
		return ApiResponse.ok(followQueryService.followings(loginMember.memberId(), memberId, page, size));
	}

	/** API-FOLLOW-005 */
	@Operation(summary = "닉네임으로 회원 검색")
	@GetMapping("/api/members")
	public ApiResponse<PageResponse<FollowMemberResponse>> search(
		@AuthenticationPrincipal LoginMember loginMember, @RequestParam(required = false) String nickname,
		@RequestParam(required = false) Integer page, @RequestParam(required = false) Integer size) {
		return ApiResponse.ok(followQueryService.search(loginMember.memberId(), nickname, page, size));
	}

	/** API-FOLLOW-006. 비회원도 호출할 수 있어 loginMember 는 null 일 수 있다 */
	@Operation(summary = "리뷰어 프로필")
	@GetMapping("/api/members/{memberId}")
	public ApiResponse<FollowProfileResponse> profile(@AuthenticationPrincipal LoginMember loginMember,
		@PathVariable Long memberId) {
		Long myId = loginMember == null ? null : loginMember.memberId();
		return ApiResponse.ok(followQueryService.profile(myId, memberId));
	}
}
