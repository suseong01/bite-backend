package com.suseong01.bite.domain.store.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import com.suseong01.bite.domain.store.dto.StoreDetailResponse;
import com.suseong01.bite.domain.store.service.StoreDetailService;
import com.suseong01.bite.global.response.ApiResponse;
import com.suseong01.bite.global.security.LoginMember;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * 가게 상세 API. FUNC-STORE-008, API-STORE-005
 */
@Tag(name = "Store")
@RestController
@RequiredArgsConstructor
public class StoreDetailController {

	private final StoreDetailService storeDetailService;

	/**
	 * API-STORE-005. 비회원도 호출할 수 있어 loginMember 는 null 일 수 있다(null 이면 my=null 이고 최근 본 가게에 기록하지 않는다).
	 */
	@Operation(summary = "가게 상세",
		description = "가게의 기본 정보, 평점 요약, 대표 리뷰 사진(최대 10장), 대표사진, 배지를 돌려준다. 로그인한 회원이면 my 에 찜·리뷰 상태를 "
			+ "채우고 최근 본 가게에 기록한다(기록에 실패해도 응답은 성공). 폐업 가게도 조회된다.")
	@GetMapping("/api/stores/{storeId}")
	public ApiResponse<StoreDetailResponse> detail(
		@AuthenticationPrincipal LoginMember loginMember,
		@Parameter(description = "가게 ID. 1 이상")
		@PathVariable Long storeId) {
		Long memberId = loginMember == null ? null : loginMember.memberId();
		return ApiResponse.ok(storeDetailService.get(memberId, storeId));
	}
}
