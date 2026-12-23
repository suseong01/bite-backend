package com.suseong01.bite.domain.myp.controller;

import static org.mockito.ArgumentMatchers.anyLong;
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
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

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

import com.suseong01.bite.domain.myp.service.MypReviewBookmarkService;
import com.suseong01.bite.domain.myp.service.MypWishService;
import com.suseong01.bite.domain.review.dto.ReviewBookmarkItem;
import com.suseong01.bite.domain.review.dto.ReviewCard;
import com.suseong01.bite.domain.review.dto.ReviewCreateResponse;
import com.suseong01.bite.domain.review.facade.ReviewFacade;
import com.suseong01.bite.domain.store.dto.StoreCardResponse;
import com.suseong01.bite.domain.store.dto.StoreStatus;
import com.suseong01.bite.domain.store.dto.StoreWishListItem;
import com.suseong01.bite.domain.store.dto.StoreWishPinRow;
import com.suseong01.bite.domain.store.dto.StoreWishPins;
import com.suseong01.bite.domain.store.dto.StoreWishRow;
import com.suseong01.bite.domain.store.facade.StoreFacade;
import com.suseong01.bite.global.exception.GlobalExceptionHandler;
import com.suseong01.bite.global.response.PageResponse;
import com.suseong01.bite.global.security.LoginMember;

/**
 * API-MYP-001·003·004·007·008 의 경로·본문 해석·응답·에러 변환. facade 만 대역이다.
 */
class MypWishControllerTest {

	private static final long ME = 7L;

	private StoreFacade storeFacade;
	private ReviewFacade reviewFacade;
	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		storeFacade = mock(StoreFacade.class);
		reviewFacade = mock(ReviewFacade.class);
		mockMvc = MockMvcBuilders.standaloneSetup(
				new MypWishController(new MypWishService(storeFacade)),
				new MypReviewBookmarkController(new MypReviewBookmarkService(reviewFacade)))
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

	@Test
	@DisplayName("저장은 wishId 와 +09:00 시각을 돌려주고, 중복이면 409 WISH_ALREADY_EXISTS 다")
	void create() throws Exception {
		when(storeFacade.createWish(ME, 1024L, "메모")).thenReturn(Optional.of(
			new StoreWishRow(55L, 1024L, "메모", LocalDateTime.of(2026, 12, 10, 14, 10, 1))));

		mockMvc.perform(post("/api/me/wishes").contentType(MediaType.APPLICATION_JSON)
				.content("{\"storeId\":1024,\"reason\":\"메모\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.wishId").value(55))
			.andExpect(jsonPath("$.data.createdAt").value("2026-12-10T14:10:01+09:00"));
		mockMvc.perform(post("/api/me/wishes").contentType(MediaType.APPLICATION_JSON).content("{\"storeId\":1}"))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("WISH_ALREADY_EXISTS"));
	}

	@Test
	@DisplayName("PATCH 는 reason 필드가 없으면 400, null 이면 삭제로 전달한다 (AC-MYP-002-03·04)")
	void update() throws Exception {
		when(storeFacade.updateWishReason(ME, 55L, null)).thenReturn(Optional.of(
			new StoreWishRow(55L, 1024L, null, LocalDateTime.of(2026, 12, 10, 14, 10))));

		mockMvc.perform(patch("/api/me/wishes/55").contentType(MediaType.APPLICATION_JSON).content("{}"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("INVALID_INPUT"));
		mockMvc.perform(patch("/api/me/wishes/55").contentType(MediaType.APPLICATION_JSON)
				.content("{\"reason\":null}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.wishId").value(55));
		mockMvc.perform(patch("/api/me/wishes/99").contentType(MediaType.APPLICATION_JSON)
				.content("{\"reason\":\"a\"}"))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value("WISH_NOT_FOUND"));
	}

	@Test
	@DisplayName("해제할 저장이 없으면 404, wishId 가 숫자가 아니면 400 이다")
	void deleteWish() throws Exception {
		when(storeFacade.deleteWish(eq(ME), anyLong())).thenReturn(true, false);

		mockMvc.perform(delete("/api/me/wishes/55")).andExpect(status().isOk());
		mockMvc.perform(delete("/api/me/wishes/55")).andExpect(jsonPath("$.code").value("WISH_NOT_FOUND"));
		mockMvc.perform(delete("/api/me/wishes/abc")).andExpect(jsonPath("$.code").value("INVALID_INPUT"));
	}

	@Test
	@DisplayName("북마크 등록·해제는 최종 상태를 돌려준다")
	void bookmark() throws Exception {
		mockMvc.perform(put("/api/me/review-bookmarks/880"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.reviewId").value(880))
			.andExpect(jsonPath("$.data.bookmarked").value(true));
		mockMvc.perform(delete("/api/me/review-bookmarks/880"))
			.andExpect(jsonPath("$.data.bookmarked").value(false));
		mockMvc.perform(get("/api/me/review-bookmarks/880")).andExpect(jsonPath("$.code").value("API_NOT_FOUND"));
	}

	@Test
	@DisplayName("저장 목록은 storeCard 필드에 lat·lng·wishId·reason·wishedAt 을 붙인다")
	void list() throws Exception {
		StoreCardResponse card = new StoreCardResponse(1024L, "가게", "일식", null, "마포구", "홍대", null, null, null, null, 0,
			StoreStatus.CLOSED, null);
		LocalDateTime wishedAt = LocalDateTime.of(2026, 12, 10, 14, 10, 1);
		when(storeFacade.findWishPage(ME, null, null, null, null, null)).thenReturn(PageResponse.of(List.of(
			new StoreWishListItem(card, 55L, "메모", wishedAt, new BigDecimal("37.5563120"),
				new BigDecimal("126.9236410")),
			new StoreWishListItem(card, 54L, null, wishedAt, null, null)), 0, 20, 2));

		mockMvc.perform(get("/api/me/wishes"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.items[0].storeId").value(1024))
			.andExpect(jsonPath("$.data.items[0].status").value("CLOSED"))
			.andExpect(jsonPath("$.data.items[0].wishId").value(55))
			.andExpect(jsonPath("$.data.items[0].reason").value("메모"))
			.andExpect(jsonPath("$.data.items[0].wishedAt").value("2026-12-10T14:10:01+09:00"))
			.andExpect(jsonPath("$.data.items[0].lat").value(37.556312))
			.andExpect(jsonPath("$.data.items[0].lng").value(126.923641))
			.andExpect(jsonPath("$.data.items[1].lat").value((Object) null))
			.andExpect(jsonPath("$.data.items[1].lng").value((Object) null))
			.andExpect(jsonPath("$.data.totalCount").value(2));
	}

	@Test
	@DisplayName("저장 목록의 keyword 는 store 에 그대로 전달한다")
	void listByKeyword() throws Exception {
		when(storeFacade.findWishPage(ME, null, "라멘", null, null, null))
			.thenReturn(PageResponse.of(List.of(), 0, 20, 0));

		mockMvc.perform(get("/api/me/wishes").param("keyword", "라멘"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.totalCount").value(0));
		verify(storeFacade).findWishPage(ME, null, "라멘", null, null, null);
	}

	@Test
	@DisplayName("핀은 items 와 excludedCount 를 돌려준다")
	void pins() throws Exception {
		when(storeFacade.findWishPins(ME, 3)).thenReturn(new StoreWishPins(List.of(new StoreWishPinRow(55L, 1024L,
			"가게", new BigDecimal("37.5563120"), new BigDecimal("126.9236410"), 3, StoreStatus.OPEN, null)), 1));

		mockMvc.perform(get("/api/me/pins").param("categoryId", "3"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.items[0].lat").value(37.556312))
			.andExpect(jsonPath("$.data.items[0].categoryId").value(3))
			.andExpect(jsonPath("$.data.excludedCount").value(1));
	}

	@Test
	@DisplayName("북마크 목록은 reviewCard 필드에 bookmarkedAt 을 붙인다")
	void bookmarkList() throws Exception {
		OffsetDateTime time = OffsetDateTime.of(2026, 12, 10, 9, 30, 1, 0, ZoneOffset.ofHours(9));
		ReviewCard card = new ReviewCard(880L, new BigDecimal("4.5"), "본문", List.of(), List.of(), time,
			new ReviewCreateResponse.Reviewer(12L, "면요정", null, List.of("일식")),
			new ReviewCreateResponse.Store(1024L, "가게"));
		when(reviewFacade.findBookmarkPage(ME, null, null))
			.thenReturn(PageResponse.of(List.of(new ReviewBookmarkItem(card, time)), 0, 20, 1));

		mockMvc.perform(get("/api/me/review-bookmarks"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.items[0].reviewId").value(880))
			.andExpect(jsonPath("$.data.items[0].reviewer.expertCategories[0]").value("일식"))
			.andExpect(jsonPath("$.data.items[0].store.storeId").value(1024))
			.andExpect(jsonPath("$.data.items[0].bookmarkedAt").value("2026-12-10T09:30:01+09:00"));
	}
}
