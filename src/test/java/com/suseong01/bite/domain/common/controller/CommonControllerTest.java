package com.suseong01.bite.domain.common.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.suseong01.bite.domain.common.CommonTestFixtures;
import com.suseong01.bite.domain.common.service.CategoryService;
import com.suseong01.bite.domain.common.service.RegionService;

/**
 * API-COMMON-001, API-COMMON-002 응답 형식 (경로와 JSON 필드)
 */
class CommonControllerTest {

	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		CategoryService categoryService = new CategoryService(CommonTestFixtures::baseCategories);
		RegionService regionService = new RegionService(CommonTestFixtures::regions);
		mockMvc = MockMvcBuilders
			.standaloneSetup(new CategoryController(categoryService), new RegionController(regionService))
			.build();
	}

	@Test
	@DisplayName("GET /api/categories: 공통 응답 형식으로 기본 카테고리 9종을 돌려준다")
	void getCategories() throws Exception {
		mockMvc.perform(get("/api/categories"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.success").value(true))
			.andExpect(jsonPath("$.code").doesNotExist())
			.andExpect(jsonPath("$.message").doesNotExist())
			.andExpect(jsonPath("$.data.items.length()").value(9))
			.andExpect(jsonPath("$.data.items[0].categoryId").value(1))
			.andExpect(jsonPath("$.data.items[0].name").value("한식"))
			.andExpect(jsonPath("$.data.items[0].children").isArray())
			.andExpect(jsonPath("$.data.items[0].children.length()").value(0))
			.andExpect(jsonPath("$.data.items[8].name").value("기타"));
	}

	@Test
	@DisplayName("GET /api/regions: 전국 > 시도 > 시군구 트리를 돌려준다")
	void getRegions() throws Exception {
		mockMvc.perform(get("/api/regions"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.success").value(true))
			.andExpect(jsonPath("$.data.items.length()").value(1))
			.andExpect(jsonPath("$.data.items[0].regionId").value(1))
			.andExpect(jsonPath("$.data.items[0].name").value("전국"))
			.andExpect(jsonPath("$.data.items[0].level").value("COUNTRY"))
			.andExpect(jsonPath("$.data.items[0].children[0].level").value("SIDO"))
			.andExpect(jsonPath("$.data.items[0].children[3].name").value("서울특별시"))
			.andExpect(jsonPath("$.data.items[0].children[3].children[0].name").value("강남구"))
			.andExpect(jsonPath("$.data.items[0].children[3].children[0].level").value("SIGUNGU"))
			.andExpect(jsonPath("$.data.items[0].children[3].children[0].children").isArray());
	}
}
