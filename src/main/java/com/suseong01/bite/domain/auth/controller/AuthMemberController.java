package com.suseong01.bite.domain.auth.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.suseong01.bite.domain.auth.dto.AuthAvailabilityResponse;
import com.suseong01.bite.domain.auth.dto.AuthEmailCheckRequest;
import com.suseong01.bite.domain.auth.dto.AuthNicknameCheckRequest;
import com.suseong01.bite.domain.auth.dto.AuthSignupRequest;
import com.suseong01.bite.domain.auth.dto.AuthSignupResponse;
import com.suseong01.bite.domain.auth.service.AuthMemberService;
import com.suseong01.bite.global.response.ApiResponse;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 * 회원가입·중복 확인 API. API-AUTH-001, API-AUTH-002, API-AUTH-003
 */
@RestController
@RequestMapping("/api/members")
@RequiredArgsConstructor
public class AuthMemberController {

	private final AuthMemberService authMemberService;

	/** API-AUTH-001 */
	@PostMapping
	public ApiResponse<AuthSignupResponse> signup(@Valid @RequestBody AuthSignupRequest request) {
		Long memberId = authMemberService.signup(request.email(), request.password(), request.nickname());
		return ApiResponse.ok(AuthSignupResponse.builder()
			.memberId(memberId)
			.email(request.email())
			.nickname(request.nickname())
			.build());
	}

	/** API-AUTH-002 */
	@GetMapping("/check-email")
	public ApiResponse<AuthAvailabilityResponse> checkEmail(@Valid AuthEmailCheckRequest request) {
		return ApiResponse.ok(
			AuthAvailabilityResponse.builder().available(authMemberService.isEmailAvailable(request.email())).build());
	}

	/** API-AUTH-003 (로그인 회원의 '내 현재 닉네임' 예외는 로그인 기능 이슈에서 추가) */
	@GetMapping("/check-nickname")
	public ApiResponse<AuthAvailabilityResponse> checkNickname(@Valid AuthNicknameCheckRequest request) {
		return ApiResponse.ok(AuthAvailabilityResponse.builder()
			.available(authMemberService.isNicknameAvailable(request.nickname()))
			.build());
	}
}
