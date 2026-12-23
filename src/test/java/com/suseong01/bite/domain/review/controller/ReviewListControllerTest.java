package com.suseong01.bite.domain.review.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.suseong01.bite.domain.review.dto.ReviewCreateResponse;
import com.suseong01.bite.domain.review.dto.ReviewListItem;
import com.suseong01.bite.domain.review.exception.ReviewErrorCode;
import com.suseong01.bite.domain.review.service.ReviewListService;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalErrorCode;
import com.suseong01.bite.global.exception.GlobalExceptionHandler;
import com.suseong01.bite.global.response.PageResponse;
import com.suseong01.bite.global.security.LoginMember;

/**
 * API-REVIEW-003 경로·쿼리 파라미터·응답 JSON·에러 응답. 보안 필터 없이 컨트롤러만 확인한다.
 */
class ReviewListControllerTest {

	private static final String URL = "/api/stores/1024/reviews";

	private ReviewListService service;
	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		service = mock(ReviewListService.class);
		mockMvc = MockMvcBuilders.standaloneSetup(new ReviewListController(service))
			.setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
			.setControllerAdvice(new GlobalExceptionHandler())
			.build();
	}

	@AfterEach
	void tearDown() {
		SecurityContextHolder.clearContext();
	}

	private void loginAs(long memberId) {
		SecurityContextHolder.getContext().setAuthentication(
			new UsernamePasswordAuthenticationToken(new LoginMember(memberId, "USER"), null, List.of()));
	}

	private PageResponse<ReviewListItem> onePage() {
		ReviewListItem item = new ReviewListItem(880L, new BigDecimal("4.5"), "국물이 진하고 면이 탱탱해요.",
			List.of("토리파이탄"),
			List.of(new ReviewCreateResponse.Photo(7001L, "https://cdn.bite.example/reviews/2026/12/3f2a9c1e.jpg", 1)),
			OffsetDateTime.of(2026, 12, 6, 16, 10, 2, 0, ZoneOffset.of("+09:00")),
			new ReviewCreateResponse.Reviewer(12L, "면요정", null, List.of("일식")),
			new ReviewCreateResponse.Store(1024L, "멘야하나비 홍대점"),
			new BigDecimal("2.150"), false, false);
		return PageResponse.of(List.of(item), 0, 20, 1);
	}

	@Test
	@DisplayName("비회원도 호출할 수 있고 memberId 는 null 로, 파라미터를 안 보내면 null 로 서비스에 넘긴다")
	void anonymousWithoutParams() throws Exception {
		when(service.list(any(), eq(1024L), any(), any(), any())).thenReturn(onePage());

		mockMvc.perform(get(URL))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.success").value(true));

		verify(service).list(null, 1024L, null, null, null);
	}

	@Test
	@DisplayName("로그인하면 토큰의 회원 ID 를 서비스에 넘기고, sort·page·size 를 그대로 전달한다")
	void loggedInWithParams() throws Exception {
		loginAs(7L);
		when(service.list(any(), eq(1024L), any(), any(), any())).thenReturn(onePage());

		mockMvc.perform(get(URL).param("sort", "weight,desc").param("page", "2").param("size", "10"))
			.andExpect(status().isOk());

		verify(service).list(7L, 1024L, "weight,desc", 2, 10);
	}

	@Test
	@DisplayName("페이지 응답과 리뷰 카드 필드를 JSON 으로 내려준다")
	void responseShape() throws Exception {
		when(service.list(any(), eq(1024L), any(), any(), any())).thenReturn(onePage());

		mockMvc.perform(get(URL))
			.andExpect(jsonPath("$.data.page").value(0))
			.andExpect(jsonPath("$.data.size").value(20))
			.andExpect(jsonPath("$.data.totalCount").value(1))
			.andExpect(jsonPath("$.data.hasNext").value(false))
			.andExpect(jsonPath("$.data.items[0].reviewId").value(880))
			.andExpect(jsonPath("$.data.items[0].rating").value(4.5))
			.andExpect(jsonPath("$.data.items[0].menus[0]").value("토리파이탄"))
			.andExpect(jsonPath("$.data.items[0].photos[0].sortOrder").value(1))
			.andExpect(jsonPath("$.data.items[0].createdAt").value(Matchers.endsWith("+09:00")))
			.andExpect(jsonPath("$.data.items[0].reviewer.profileImageUrl").value(Matchers.nullValue()))
			.andExpect(jsonPath("$.data.items[0].reviewer.expertCategories[0]").value("일식"))
			.andExpect(jsonPath("$.data.items[0].store.name").value("멘야하나비 홍대점"))
			.andExpect(jsonPath("$.data.items[0].weight").value(2.15))
			.andExpect(jsonPath("$.data.items[0].bookmarked").value(false))
			.andExpect(jsonPath("$.data.items[0].mine").value(false));
	}

	@Test
	@DisplayName("리뷰가 없으면 items 가 빈 배열이다")
	void emptyItems() throws Exception {
		when(service.list(any(), eq(1024L), any(), any(), any())).thenReturn(PageResponse.of(List.of(), 0, 20, 0));

		mockMvc.perform(get(URL))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.items").isEmpty())
			.andExpect(jsonPath("$.data.totalCount").value(0))
			.andExpect(jsonPath("$.data.hasNext").value(false));
	}

	@Test
	@DisplayName("반영도가 없는(배치 전) 리뷰는 weight 가 null 이다")
	void nullWeight() throws Exception {
		ReviewListItem item = new ReviewListItem(881L, new BigDecimal("4.0"), "맛있다", List.of(), List.of(),
			OffsetDateTime.of(2026, 12, 6, 16, 10, 2, 0, ZoneOffset.of("+09:00")),
			new ReviewCreateResponse.Reviewer(7L, "라멘러버", null, List.of()),
			new ReviewCreateResponse.Store(1024L, "멘야하나비 홍대점"), null, true, true);
		when(service.list(any(), eq(1024L), any(), any(), any()))
			.thenReturn(PageResponse.of(List.of(item), 0, 20, 1));

		mockMvc.perform(get(URL))
			.andExpect(jsonPath("$.data.items[0].weight").value(Matchers.nullValue()))
			.andExpect(jsonPath("$.data.items[0].mine").value(true))
			.andExpect(jsonPath("$.data.items[0].bookmarked").value(true));
	}

	@Test
	@DisplayName("STORE_NOT_FOUND 는 404 로 응답한다")
	void storeNotFound() throws Exception {
		when(service.list(any(), eq(1024L), any(), any(), any()))
			.thenThrow(new BusinessException(ReviewErrorCode.STORE_NOT_FOUND));

		mockMvc.perform(get(URL))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value("STORE_NOT_FOUND"));
	}

	@Test
	@DisplayName("INVALID_SORT 는 400 으로 응답한다")
	void invalidSort() throws Exception {
		when(service.list(any(), eq(1024L), any(), any(), any()))
			.thenThrow(new BusinessException(GlobalErrorCode.INVALID_SORT));

		mockMvc.perform(get(URL).param("sort", "likes,desc"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("INVALID_SORT"));
	}

	@Test
	@DisplayName("page·size·storeId 가 숫자가 아니면 INVALID_INPUT 이고 서비스를 부르지 않는다")
	void nonNumericParams() throws Exception {
		mockMvc.perform(get(URL).param("page", "abc"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("INVALID_INPUT"));
		mockMvc.perform(get(URL).param("size", "many"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("INVALID_INPUT"));
		mockMvc.perform(get("/api/stores/abc/reviews"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("INVALID_INPUT"));

		verifyNoInteractions(service);
	}
}
