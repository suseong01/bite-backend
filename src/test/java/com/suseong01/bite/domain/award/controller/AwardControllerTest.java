package com.suseong01.bite.domain.award.controller;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.suseong01.bite.domain.award.dto.AwardGroupListResponse;
import com.suseong01.bite.domain.award.dto.AwardYearListResponse;
import com.suseong01.bite.domain.award.service.AwardQueryService;
import com.suseong01.bite.global.exception.GlobalExceptionHandler;
import com.suseong01.bite.global.response.PageResponse;

/**
 * API-AWARD-001~003 경로·쿼리 파라미터·응답 JSON. 보안 필터 없이 컨트롤러만 확인한다.
 */
class AwardControllerTest {

	private AwardQueryService service;
	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		service = mock(AwardQueryService.class);
		mockMvc = MockMvcBuilders.standaloneSetup(new AwardController(service))
			.setControllerAdvice(new GlobalExceptionHandler())
			.build();
	}

	@Test
	@DisplayName("연도 목록을 data.items 로 내려 보낸다")
	void years() throws Exception {
		when(service.years()).thenReturn(new AwardYearListResponse(List.of(2026, 2025)));

		mockMvc.perform(get("/api/bite100/years"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.items[0]").value(2026));
	}

	@Test
	@DisplayName("카드 목록은 지역·분야·가게 수를 내려 보낸다")
	void groups() throws Exception {
		when(service.groups(2026, 1, 3)).thenReturn(new AwardGroupListResponse(2026,
			List.of(new AwardGroupListResponse.Item(new AwardGroupListResponse.Region(1, "전국"),
				new AwardGroupListResponse.Category(3, "일식"), 100))));

		mockMvc.perform(get("/api/bite100/groups").param("year", "2026").param("regionId", "1")
				.param("categoryId", "3"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.year").value(2026))
			.andExpect(jsonPath("$.data.items[0].region.name").value("전국"))
			.andExpect(jsonPath("$.data.items[0].category.categoryId").value(3))
			.andExpect(jsonPath("$.data.items[0].count").value(100));
	}

	@Test
	@DisplayName("명단은 페이지 응답이다")
	void selections() throws Exception {
		when(service.selections(2026, null, null, 1, 10)).thenReturn(PageResponse.of(List.of(), 1, 10, 0));

		mockMvc.perform(get("/api/bite100/selections").param("year", "2026").param("page", "1").param("size", "10"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.page").value(1))
			.andExpect(jsonPath("$.data.totalCount").value(0))
			.andExpect(jsonPath("$.data.items").isEmpty());
	}

	@Test
	@DisplayName("숫자가 아닌 year 는 400 INVALID_INPUT")
	void nonNumericYear() throws Exception {
		mockMvc.perform(get("/api/bite100/groups").param("year", "abc"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("INVALID_INPUT"));
	}
}
