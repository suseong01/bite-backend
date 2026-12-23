package com.suseong01.bite.domain.auth.controller;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.suseong01.bite.domain.auth.dto.AuthMyNicknameRequest;
import com.suseong01.bite.domain.auth.dto.AuthMyNicknameResponse;
import com.suseong01.bite.domain.auth.dto.AuthMyPasswordRequest;
import com.suseong01.bite.domain.auth.dto.AuthMyProfileResponse;
import com.suseong01.bite.domain.auth.dto.AuthMyWithdrawRequest;
import com.suseong01.bite.domain.auth.service.AuthMyService;
import com.suseong01.bite.global.response.ApiResponse;
import com.suseong01.bite.global.security.LoginMember;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 * 내 정보 API. API-AUTH-009, API-AUTH-010, API-AUTH-011, API-AUTH-014
 */
@Tag(name = "Auth")
@RestController
@RequestMapping("/api/me")
@RequiredArgsConstructor
public class AuthMyController {

	private final AuthMyService authMyService;
	private final AuthRefreshCookieFactory refreshCookieFactory;

	/** API-AUTH-009 */
	@Operation(summary = "MY 프로필 조회", description = "로그인한 본인의 프로필, 계정 정보, 리뷰·팔로워·팔로잉 수를 준다.")
	@GetMapping
	public ApiResponse<AuthMyProfileResponse> getMyProfile(@AuthenticationPrincipal LoginMember loginMember) {
		return ApiResponse.ok(authMyService.getProfile(loginMember.memberId()));
	}

	/** API-AUTH-010 */
	@Operation(summary = "닉네임 변경", description = "로그인한 본인의 닉네임을 바꾼다. 지금 닉네임과 같으면 바꾸지 않고 성공으로 답한다.")
	@PatchMapping
	public ApiResponse<AuthMyNicknameResponse> changeNickname(@AuthenticationPrincipal LoginMember loginMember,
		@Valid @RequestBody AuthMyNicknameRequest request) {
		return ApiResponse.ok(authMyService.changeNickname(loginMember.memberId(), request.nickname()));
	}

	/** API-AUTH-011 */
	@Operation(summary = "비밀번호 변경·설정", description = "비밀번호가 있으면 현재 비밀번호를 확인해 바꾸고, 구글 가입자는 현재 비밀번호 없이 처음 설정한다. 성공하면 모든 기기의 Refresh Token 이 폐기된다.")
	@PutMapping("/password")
	public ApiResponse<Void> changePassword(@AuthenticationPrincipal LoginMember loginMember,
		@Valid @RequestBody AuthMyPasswordRequest request) {
		authMyService.changePassword(loginMember.memberId(), request.currentPassword(), request.newPassword());
		return ApiResponse.ok();
	}

	/** API-AUTH-014 */
	@Operation(summary = "회원 탈퇴", description = "비밀번호 또는 구글 재인증 토큰(reauthToken)으로 본인 확인 후 탈퇴 처리한다. 둘 다 보내면 reauthToken 을 먼저 검증한다. 회원 행은 남기고 이메일·닉네임을 익명화하며, Refresh 쿠키를 지운다.")
	@DeleteMapping
	public ResponseEntity<ApiResponse<Void>> withdraw(@AuthenticationPrincipal LoginMember loginMember,
		@Valid @RequestBody AuthMyWithdrawRequest request) {
		authMyService.withdraw(loginMember.memberId(), request.password(), request.reauthToken());
		return ResponseEntity.ok()
			.header(HttpHeaders.SET_COOKIE, refreshCookieFactory.delete().toString())
			.body(ApiResponse.ok());
	}

}
