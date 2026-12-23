package com.suseong01.bite.domain.myp.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.suseong01.bite.domain.myp.dto.MypStoreStatus;
import com.suseong01.bite.domain.store.dto.StoreImageSource;
import com.suseong01.bite.domain.myp.dto.MypWishListCreateRequest;
import com.suseong01.bite.domain.myp.dto.MypWishListDetailResponse;
import com.suseong01.bite.domain.myp.dto.MypWishListResponse;
import com.suseong01.bite.domain.myp.dto.MypWishListStoreResponse;
import com.suseong01.bite.domain.myp.dto.MypWishListSummaryResponse;
import com.suseong01.bite.domain.myp.dto.MypWishListUpdateRequest;
import com.suseong01.bite.domain.myp.dto.MypWishListsResponse;
import com.suseong01.bite.domain.myp.exception.MypErrorCode;
import com.suseong01.bite.domain.myp.service.MypWishListService;
import com.suseong01.bite.domain.myp.service.MypWishListStoreService;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalExceptionHandler;
import com.suseong01.bite.global.response.PageResponse;
import com.suseong01.bite.global.security.LoginMember;

/**
 * API-MYP-013~019 경로·본문 해석·응답 JSON·에러 응답. 보안 필터 없이 컨트롤러만 확인한다. FUNC-MYP-012
 * 특히 PATCH 는 "필드 없음"과 "null 을 보냄"이 서비스까지 구분되어 전달되는지 본다.
 */
class MypWishListControllerTest {

	private static final long ME = 7L;
	private static final OffsetDateTime TIME = OffsetDateTime.of(2026, 12, 20, 15, 10, 0, 0, ZoneOffset.ofHours(9));

	private MypWishListService listService;
	private MypWishListStoreService storeService;
	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		listService = mock(MypWishListService.class);
		storeService = mock(MypWishListStoreService.class);
		mockMvc = MockMvcBuilders.standaloneSetup(new MypWishListController(listService, storeService))
			.setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
			.setControllerAdvice(new GlobalExceptionHandler())
			.build();
		SecurityContextHolder.getContext().setAuthentication(
			new UsernamePasswordAuthenticationToken(new LoginMember(ME, "USER"), null, List.of()));
	}

	@AfterEach
	void tearDown() {
		SecurityContextHolder.clearContext();
	}

	private static MypWishListResponse list(String name, String memo) {
		return new MypWishListResponse(7L, name, memo, 0, TIME, TIME);
	}

	@Test
	@DisplayName("POST /api/me/wish-lists 는 토큰의 회원 ID 로 만들고 목록을 돌려준다")
	void create() throws Exception {
		when(listService.create(eq(ME), any(MypWishListCreateRequest.class))).thenReturn(list("주말 브런치", "홍대"));

		mockMvc.perform(post("/api/me/wish-lists").contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\":\"주말 브런치\",\"memo\":\"홍대\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.success").value(true))
			.andExpect(jsonPath("$.code").doesNotExist())
			.andExpect(jsonPath("$.data.listId").value(7))
			.andExpect(jsonPath("$.data.name").value("주말 브런치"))
			.andExpect(jsonPath("$.data.storeCount").value(0))
			.andExpect(jsonPath("$.data.createdAt").value("2026-12-20T15:10:00+09:00"));
		verify(listService).create(eq(ME), argThat(r -> "주말 브런치".equals(r.name()) && "홍대".equals(r.memo())));
	}

	@Test
	@DisplayName("이름이 겹치면 409 WISH_LIST_NAME_DUPLICATE 응답이다 (AC-MYP-012-02)")
	void createDuplicate() throws Exception {
		when(listService.create(eq(ME), any())).thenThrow(new BusinessException(MypErrorCode.WISH_LIST_NAME_DUPLICATE));

		mockMvc.perform(post("/api/me/wish-lists").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"a\"}"))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.success").value(false))
			.andExpect(jsonPath("$.code").value("WISH_LIST_NAME_DUPLICATE"))
			.andExpect(jsonPath("$.data").doesNotExist());
	}

	@Test
	@DisplayName("GET /api/me/wish-lists 는 totalWishCount 와 목록(대표 사진 포함)을 돌려준다")
	void listAll() throws Exception {
		when(listService.list(ME)).thenReturn(new MypWishListsResponse(12, List.of("https://cdn.test/t.webp"), List.of(
			new MypWishListSummaryResponse(7L, "주말 브런치", null, 3, List.of("https://cdn.test/a.webp"), TIME, TIME))));

		mockMvc.perform(get("/api/me/wish-lists"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.totalWishCount").value(12))
			.andExpect(jsonPath("$.data.totalThumbnails[0]").value("https://cdn.test/t.webp"))
			.andExpect(jsonPath("$.data.items[0].memo").value((Object) null))
			.andExpect(jsonPath("$.data.items[0].storeCount").value(3))
			.andExpect(jsonPath("$.data.items[0].thumbnails[0]").value("https://cdn.test/a.webp"));
	}

	@Test
	@DisplayName("PATCH 는 JSON 에 없는 필드를 '보내지 않음'으로 전달한다")
	void patchAbsentFields() throws Exception {
		when(listService.update(eq(ME), eq(7L), any())).thenReturn(list("새 이름", null));

		mockMvc.perform(patch("/api/me/wish-lists/7").contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\":\"새 이름\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.name").value("새 이름"));
		verify(listService).update(eq(ME), eq(7L), argThat((MypWishListUpdateRequest r) ->
			r.isNameSent() && "새 이름".equals(r.getName()) && !r.isMemoSent()));
	}

	@Test
	@DisplayName("PATCH 에서 \"memo\": null 은 '보냄(삭제)'으로 전달해 필드 없음과 구분한다 (AC-MYP-012 수정)")
	void patchExplicitNullMemo() throws Exception {
		when(listService.update(eq(ME), eq(7L), any())).thenReturn(list("그대로", null));

		mockMvc.perform(patch("/api/me/wish-lists/7").contentType(MediaType.APPLICATION_JSON)
				.content("{\"memo\":null}"))
			.andExpect(status().isOk());
		verify(listService).update(eq(ME), eq(7L), argThat((MypWishListUpdateRequest r) ->
			!r.isNameSent() && r.isMemoSent() && r.getMemo() == null));
	}

	@Test
	@DisplayName("DELETE 는 data 없이 성공하고, 남의 목록이면 404 WISH_LIST_NOT_FOUND 다 (AC-MYP-012-03)")
	void deleteList() throws Exception {
		mockMvc.perform(delete("/api/me/wish-lists/7"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.success").value(true))
			.andExpect(jsonPath("$.data").doesNotExist());
		verify(listService).delete(ME, 7L);

		org.mockito.Mockito.doThrow(new BusinessException(MypErrorCode.WISH_LIST_NOT_FOUND))
			.when(listService).delete(ME, 99L);
		mockMvc.perform(delete("/api/me/wish-lists/99"))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value("WISH_LIST_NOT_FOUND"));
	}

	@Test
	@DisplayName("listId 가 숫자가 아니면 400 INVALID_INPUT")
	void nonNumericListId() throws Exception {
		mockMvc.perform(delete("/api/me/wish-lists/abc"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("INVALID_INPUT"));
	}

	@Test
	@DisplayName("GET 상세는 쿼리 파라미터를 서비스로 넘기고 가게 항목의 좌표·평점·썸네일을 내려준다")
	void detail() throws Exception {
		MypWishListStoreResponse store = new MypWishListStoreResponse(1024L, "멘야하나비", "일식", "마포구", "홍대", "서울 마포구",
			new BigDecimal("37.5563000"), new BigDecimal("126.9236000"), new BigDecimal("4.312"),
			"https://cdn.test/1.webp", StoreImageSource.REVIEW,
			MypStoreStatus.OPEN, 55L, null, TIME);
		when(storeService.detail(ME, 7L, 3, "라멘", 1, 10)).thenReturn(new MypWishListDetailResponse(7L, "주말 브런치",
			null, 5, PageResponse.of(List.of(store), 1, 10, 11)));

		mockMvc.perform(get("/api/me/wish-lists/7?categoryId=3&keyword=라멘&page=1&size=10"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.storeCount").value(5))
			.andExpect(jsonPath("$.data.stores.totalCount").value(11))
			.andExpect(jsonPath("$.data.stores.page").value(1))
			.andExpect(jsonPath("$.data.stores.hasNext").value(false))
			.andExpect(jsonPath("$.data.stores.items[0].areaName").value("홍대"))
			.andExpect(jsonPath("$.data.stores.items[0].lat").value(37.5563))
			.andExpect(jsonPath("$.data.stores.items[0].weightedScore").value(4.312))
			.andExpect(jsonPath("$.data.stores.items[0].thumbnailUrl").value("https://cdn.test/1.webp"))
			.andExpect(jsonPath("$.data.stores.items[0].status").value("OPEN"))
			.andExpect(jsonPath("$.data.stores.items[0].reason").value((Object) null));
	}

	@Test
	@DisplayName("PUT·DELETE /stores/{storeId} 는 담기·빼기를 부르고 data 없이 성공한다")
	void addAndRemoveStore() throws Exception {
		mockMvc.perform(put("/api/me/wish-lists/7/stores/1024"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data").doesNotExist());
		verify(storeService).addStore(ME, 7L, 1024L);

		mockMvc.perform(delete("/api/me/wish-lists/7/stores/1024")).andExpect(status().isOk());
		verify(storeService).removeStore(ME, 7L, 1024L);
	}

	@Test
	@DisplayName("wish 에 없는 가게를 담으면 404 WISH_NOT_FOUND 응답이다 (AC-MYP-012-04)")
	void addStoreWithoutWish() throws Exception {
		org.mockito.Mockito.doThrow(new BusinessException(MypErrorCode.WISH_NOT_FOUND))
			.when(storeService).addStore(ME, 7L, 1024L);

		mockMvc.perform(put("/api/me/wish-lists/7/stores/1024"))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value("WISH_NOT_FOUND"));
	}

}
