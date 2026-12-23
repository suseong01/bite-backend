package com.suseong01.bite.domain.store.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.suseong01.bite.domain.store.dto.StorePhotoResponse;
import com.suseong01.bite.domain.store.service.StorePhotoService;
import com.suseong01.bite.global.response.ApiResponse;
import com.suseong01.bite.global.response.PageResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * 가게 사진 더보기 API. FUNC-STORE-017, API-STORE-006
 */
@Tag(name = "Store")
@RestController
@RequiredArgsConstructor
public class StorePhotoController {

	private final StorePhotoService storePhotoService;

	/**
	 * API-STORE-006. 인증이 필요 없다.
	 */
	@Operation(summary = "가게 사진 더보기",
		description = "가게에 달린 공개 리뷰(VISIBLE, 작성자 ACTIVE)의 사진 전체를 리뷰 작성 시각 내림차순, 리뷰 안 순서 오름차순으로 "
			+ "페이지 단위로 돌려준다. 가게 사진은 따로 올리지 않고 리뷰 사진만 모아 보여 준다. 폐업 가게도 조회된다.")
	@GetMapping("/api/stores/{storeId}/photos")
	public ApiResponse<PageResponse<StorePhotoResponse>> photos(
		@Parameter(description = "가게 ID. 1 이상")
		@PathVariable Long storeId,
		@Parameter(description = "0부터. 기본 0")
		@RequestParam(required = false) Integer page,
		@Parameter(description = "1~50. 기본 20")
		@RequestParam(required = false) Integer size) {
		return ApiResponse.ok(storePhotoService.list(storeId, page, size));
	}
}
