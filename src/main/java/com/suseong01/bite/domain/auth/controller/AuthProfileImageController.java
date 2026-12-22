package com.suseong01.bite.domain.auth.controller;

import java.util.List;

import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.suseong01.bite.domain.auth.dto.AuthProfileImageResponse;
import com.suseong01.bite.domain.auth.service.AuthProfileImageService;
import com.suseong01.bite.global.response.ApiResponse;
import com.suseong01.bite.global.security.LoginMember;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * 프로필 사진 API. API-AUTH-015, API-AUTH-016
 */
@Tag(name = "Auth")
@RestController
@RequestMapping("/api/me/profile-image")
@RequiredArgsConstructor
public class AuthProfileImageController {

	private final AuthProfileImageService authProfileImageService;

	/** API-AUTH-015 */
	@Operation(summary = "프로필 사진 업로드·변경",
		description = "사진 1장(10MB 이하, jpg·png·webp)을 받아 위치 정보를 지우고 저장한다. 예전 사진은 지운다.")
	@PutMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ApiResponse<AuthProfileImageResponse> change(@AuthenticationPrincipal LoginMember loginMember,
		@RequestParam("file") List<MultipartFile> files) {
		return ApiResponse.ok(authProfileImageService.change(loginMember.memberId(), files));
	}

	/** API-AUTH-016 */
	@Operation(summary = "프로필 사진 삭제", description = "프로필 사진을 지워 기본 이미지로 되돌린다. 사진이 없어도 성공이다.")
	@DeleteMapping
	public ApiResponse<Void> delete(@AuthenticationPrincipal LoginMember loginMember) {
		authProfileImageService.delete(loginMember.memberId());
		return ApiResponse.ok();
	}
}
