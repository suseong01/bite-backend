package com.suseong01.bite.domain.myp.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.suseong01.bite.domain.myp.dto.MypWishCreateRequest;
import com.suseong01.bite.domain.myp.dto.MypWishItemResponse;
import com.suseong01.bite.domain.myp.dto.MypWishPinsResponse;
import com.suseong01.bite.domain.myp.dto.MypWishResponse;
import com.suseong01.bite.domain.myp.dto.MypWishUpdateRequest;
import com.suseong01.bite.domain.myp.dto.MypWishUpdateResponse;
import com.suseong01.bite.domain.myp.service.MypWishService;
import com.suseong01.bite.global.response.ApiResponse;
import com.suseong01.bite.global.response.PageResponse;
import com.suseong01.bite.global.security.LoginMember;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * 가고 싶은 곳 API. FUNC-MYP-001~004, API-MYP-001~005
 * 회원 ID 는 토큰에서만 받는다.
 */
@Tag(name = "MyPage")
@RestController
@RequiredArgsConstructor
public class MypWishController {

	private final MypWishService wishService;

	/** API-MYP-001 */
	@Operation(summary = "가게 저장",
		description = "가게를 가고 싶은 곳에 저장한다. 메모는 선택(최대 200자). 폐업 가게는 STORE_CLOSED, "
			+ "이미 저장한 가게는 WISH_ALREADY_EXISTS 다.")
	@PostMapping("/api/me/wishes")
	public ApiResponse<MypWishResponse> create(
		@AuthenticationPrincipal LoginMember loginMember,
		@RequestBody MypWishCreateRequest request) {
		return ApiResponse.ok(wishService.create(loginMember.memberId(), request));
	}

	/** API-MYP-002 */
	@Operation(summary = "저장한 가게 목록",
		description = "폐업 가게도 status=CLOSED 로 함께 돌려준다. keyword 로 가게 이름을 검색한다. "
			+ "지도 핀용 lat·lng 를 함께 준다(좌표가 없으면 null).")
	@GetMapping("/api/me/wishes")
	public ApiResponse<PageResponse<MypWishItemResponse>> list(
		@AuthenticationPrincipal LoginMember loginMember,
		@Parameter(description = "기본 카테고리 ID")
		@RequestParam(required = false) Integer categoryId,
		@Parameter(description = "가게 이름 검색어(부분 일치, 최대 50자). 빈 문자열이면 검색 안 함")
		@RequestParam(required = false) String keyword,
		@Parameter(description = "createdAt 또는 weightedScore, 뒤에 ,asc/,desc. 기본 createdAt,desc")
		@RequestParam(required = false) String sort,
		@Parameter(description = "0부터. 기본 0")
		@RequestParam(required = false) Integer page,
		@Parameter(description = "1~50. 기본 20")
		@RequestParam(required = false) Integer size) {
		return ApiResponse.ok(wishService.list(loginMember.memberId(), categoryId, keyword, sort, page, size));
	}

	/** API-MYP-003 */
	@Operation(summary = "저장 메모 수정", description = "reason 필드는 필수이고 null 이나 빈 문자열이면 메모를 지운다.")
	@PatchMapping("/api/me/wishes/{wishId}")
	public ApiResponse<MypWishUpdateResponse> update(
		@AuthenticationPrincipal LoginMember loginMember,
		@PathVariable Long wishId,
		@RequestBody MypWishUpdateRequest request) {
		return ApiResponse.ok(wishService.update(loginMember.memberId(), wishId, request));
	}

	/** API-MYP-004 */
	@Operation(summary = "저장 해제", description = "없거나 남의 저장이면 WISH_NOT_FOUND 다.")
	@DeleteMapping("/api/me/wishes/{wishId}")
	public ApiResponse<Void> delete(
		@AuthenticationPrincipal LoginMember loginMember,
		@PathVariable Long wishId) {
		wishService.delete(loginMember.memberId(), wishId);
		return ApiResponse.ok();
	}

	/** API-MYP-005 */
	@Operation(summary = "내 맛집 지도 핀",
		description = "저장한 가게의 핀을 저장 최신순으로 전부 돌려준다. 좌표 없는 가게 수는 excludedCount 다.")
	@GetMapping("/api/me/pins")
	public ApiResponse<MypWishPinsResponse> pins(
		@AuthenticationPrincipal LoginMember loginMember,
		@Parameter(description = "기본 카테고리 ID")
		@RequestParam(required = false) Integer categoryId) {
		return ApiResponse.ok(wishService.pins(loginMember.memberId(), categoryId));
	}
}
