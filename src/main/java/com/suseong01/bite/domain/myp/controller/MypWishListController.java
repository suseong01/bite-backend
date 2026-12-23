package com.suseong01.bite.domain.myp.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.suseong01.bite.domain.myp.dto.MypWishListCreateRequest;
import com.suseong01.bite.domain.myp.dto.MypWishListDetailResponse;
import com.suseong01.bite.domain.myp.dto.MypWishListResponse;
import com.suseong01.bite.domain.myp.dto.MypWishListUpdateRequest;
import com.suseong01.bite.domain.myp.dto.MypWishListsResponse;
import com.suseong01.bite.domain.myp.service.MypWishListService;
import com.suseong01.bite.domain.myp.service.MypWishListStoreService;
import com.suseong01.bite.global.response.ApiResponse;
import com.suseong01.bite.global.security.LoginMember;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * 저장 목록 API. FUNC-MYP-012, API-MYP-013, API-MYP-014, API-MYP-015, API-MYP-016, API-MYP-017,
 * API-MYP-018, API-MYP-019
 * 회원 ID 는 토큰에서만 받고 body 로 받지 않는다.
 */
@Tag(name = "MyPage")
@RestController
@RequiredArgsConstructor
public class MypWishListController {

	private final MypWishListService wishListService;
	private final MypWishListStoreService wishListStoreService;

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
			+ "totalWishCount 는 \"전체 저장\" 개수(내가 저장한 가게 전체 수), totalThumbnails 는 그 대표 사진(최대 4장)이다.")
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

	/** API-MYP-015 */
	@Operation(summary = "저장 목록 상세",
		description = "목록의 이름·메모·전체 가게 수와 담긴 가게를 담은 시각 최근 순으로 페이지 단위로 돌려준다. "
			+ "categoryId 로 거르고 keyword 로 가게 이름을 검색한다. 지도 핀용 lat·lng 와 평점·썸네일을 함께 준다"
			+ "(좌표·평점·사진이 없으면 null). 남의 목록은 WISH_LIST_NOT_FOUND 로 숨긴다.")
	@GetMapping("/api/me/wish-lists/{listId}")
	public ApiResponse<MypWishListDetailResponse> detail(
		@AuthenticationPrincipal LoginMember loginMember,
		@PathVariable Long listId,
		@Parameter(description = "기본 카테고리 ID. 기본 카테고리가 아니면 빈 목록")
		@RequestParam(required = false) Integer categoryId,
		@Parameter(description = "가게 이름 검색어(부분 일치, 최대 50자). 빈 문자열이면 검색 안 함")
		@RequestParam(required = false) String keyword,
		@Parameter(description = "0부터. 기본 0")
		@RequestParam(required = false) Integer page,
		@Parameter(description = "1~50. 기본 20")
		@RequestParam(required = false) Integer size) {
		return ApiResponse.ok(wishListStoreService.detail(loginMember.memberId(), listId, categoryId, keyword, page,
			size));
	}

	/** API-MYP-018 */
	@Operation(summary = "저장 목록에 가게 담기",
		description = "내가 저장(wish)한 가게를 목록에 담는다. 이미 담겨 있으면 그대로 성공이다. "
			+ "저장하지 않은 가게는 WISH_NOT_FOUND 다.")
	@PutMapping("/api/me/wish-lists/{listId}/stores/{storeId}")
	public ApiResponse<Void> addStore(
		@AuthenticationPrincipal LoginMember loginMember,
		@PathVariable Long listId,
		@PathVariable Long storeId) {
		wishListStoreService.addStore(loginMember.memberId(), listId, storeId);
		return ApiResponse.ok();
	}

	/** API-MYP-019 */
	@Operation(summary = "저장 목록에서 가게 빼기",
		description = "목록에서 가게를 뺀다. 저장(wish)은 그대로 남고, 담겨 있지 않아도 성공이다.")
	@DeleteMapping("/api/me/wish-lists/{listId}/stores/{storeId}")
	public ApiResponse<Void> removeStore(
		@AuthenticationPrincipal LoginMember loginMember,
		@PathVariable Long listId,
		@PathVariable Long storeId) {
		wishListStoreService.removeStore(loginMember.memberId(), listId, storeId);
		return ApiResponse.ok();
	}

}
