package com.suseong01.bite.domain.review.controller;

import java.util.List;

import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.suseong01.bite.domain.review.dto.ReviewPhotoUploadResponse;
import com.suseong01.bite.domain.review.service.ReviewPhotoService;
import com.suseong01.bite.global.response.ApiResponse;
import com.suseong01.bite.global.security.LoginMember;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * 리뷰 사진 업로드 API. API-REVIEW-001
 */
@Tag(name = "Review")
@RestController
@RequiredArgsConstructor
public class ReviewPhotoController {

	private final ReviewPhotoService reviewPhotoService;

	/** API-REVIEW-001 */
	@Operation(summary = "리뷰 사진 업로드",
		description = "리뷰 등록 전에 사진(1~10장, 장당 10MB 이하, jpg·png·webp)을 먼저 올린다. "
			+ "EXIF 촬영 위치로 가게 반경 안인지 판정하고, 위치 정보를 지운 파일을 S3에 저장한 뒤 photoId 를 돌려준다.")
	@PostMapping(value = "/api/review-photos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ApiResponse<ReviewPhotoUploadResponse> upload(
		@AuthenticationPrincipal LoginMember loginMember,
		@RequestParam("storeId") Long storeId,
		@RequestParam("files") List<MultipartFile> files) {
		return ApiResponse.ok(reviewPhotoService.upload(loginMember.memberId(), storeId, files));
	}
}
