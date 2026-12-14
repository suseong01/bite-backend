package com.suseong01.bite.domain.auth.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.suseong01.bite.domain.auth.dto.AuthMyProfileResponse;
import com.suseong01.bite.domain.auth.service.AuthMyService;
import com.suseong01.bite.global.response.ApiResponse;
import com.suseong01.bite.global.security.LoginMember;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * 내 정보 API. API-AUTH-009 (이후 단계에서 수정·탈퇴가 이 컨트롤러에 추가된다)
 */
@Tag(name = "Auth")
@RestController
@RequestMapping("/api/me")
@RequiredArgsConstructor
public class AuthMyController {

	private final AuthMyService authMyService;

	/** API-AUTH-009 */
	@Operation(summary = "MY 프로필 조회", description = "로그인한 본인의 프로필, 계정 정보, 리뷰·팔로워·팔로잉 수를 준다.")
	@GetMapping
	public ApiResponse<AuthMyProfileResponse> getMyProfile(@AuthenticationPrincipal LoginMember loginMember) {
		return ApiResponse.ok(authMyService.getProfile(loginMember.memberId()));
	}
}
