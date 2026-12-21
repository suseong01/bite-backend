package com.suseong01.bite.domain.myp.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.suseong01.bite.domain.myp.dto.MypWishListCreateRequest;
import com.suseong01.bite.domain.myp.dto.MypWishListResponse;
import com.suseong01.bite.domain.myp.dto.MypWishListUpdateRequest;
import com.suseong01.bite.domain.myp.dto.MypWishListsResponse;
import com.suseong01.bite.domain.myp.service.MypWishListService;
import com.suseong01.bite.global.response.ApiResponse;
import com.suseong01.bite.global.security.LoginMember;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * 저장 목록 API. FUNC-MYP-012, API-MYP-013, API-MYP-014, API-MYP-016, API-MYP-017
 * 회원 ID 는 토큰에서만 받고 body 로 받지 않는다.
 */
@Tag(name = "MyPage")
@RestController
@RequiredArgsConstructor
public class MypWishListController {

	private final MypWishListService wishListService;

	/** API-MYP-013 */
	@Operation(summary = "저장 목록 만들기",
		description = "이름(1~30자)과 메모(최대 200자, 선택)를 붙인 저장 목록을 만든다. 내게 같은 이름이 있으면 "
			+ "WISH_LIST_NAME_DUPLICATE 다. 가게는 따로 담는다.")
	@PostMapping("/api/me/wish-lists")
	public ApiResponse<MypWishListResponse> create(
		@AuthenticationPrincipal LoginMember loginMember,
		@RequestBody MypWishListCreateRequest request) {
		return ApiResponse.ok(wishListService.create(loginMember.memberId(), request));
	}

	/** API-MYP-014 */
	@Operation(summary = "내 저장 목록 조회",
		description = "내 저장 목록을 만든 시각 최근 순으로 전부 돌려준다. 목록마다 담긴 가게 수와 대표 사진(최대 4장)이 있고, "
			+ "totalWishCount 는 \"전체 저장\" 개수(내가 저장한 가게 전체 수)다.")
	@GetMapping("/api/me/wish-lists")
	public ApiResponse<MypWishListsResponse> list(@AuthenticationPrincipal LoginMember loginMember) {
		return ApiResponse.ok(wishListService.list(loginMember.memberId()));
	}

	/** API-MYP-016 */
	@Operation(summary = "저장 목록 이름·메모 수정",
		description = "보낸 필드만 바꾼다(name, memo 중 하나는 필수). memo 를 null 이나 빈 문자열로 보내면 메모를 지운다. "
			+ "남의 목록은 WISH_LIST_NOT_FOUND 로 숨긴다.")
	@PatchMapping("/api/me/wish-lists/{listId}")
	public ApiResponse<MypWishListResponse> update(
		@AuthenticationPrincipal LoginMember loginMember,
		@PathVariable Long listId,
		@RequestBody MypWishListUpdateRequest request) {
		return ApiResponse.ok(wishListService.update(loginMember.memberId(), listId, request));
	}

	/** API-MYP-017 */
	@Operation(summary = "저장 목록 삭제",
		description = "목록과 담긴 가게의 연결만 지우고 저장한 가게(wish)는 그대로 둔다. 복구할 수 없다.")
	@DeleteMapping("/api/me/wish-lists/{listId}")
	public ApiResponse<Void> delete(
		@AuthenticationPrincipal LoginMember loginMember,
		@PathVariable Long listId) {
		wishListService.delete(loginMember.memberId(), listId);
		return ApiResponse.ok();
	}

}
