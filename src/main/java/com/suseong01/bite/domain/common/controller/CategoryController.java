package com.suseong01.bite.domain.common.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.suseong01.bite.domain.common.dto.CommonCategoryListResponse;
import com.suseong01.bite.domain.common.service.CategoryService;
import com.suseong01.bite.global.response.ApiResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * 기본 카테고리 9종과 특화 카테고리를 트리로 조회한다. API-COMMON-001 (인증 불필요)
 */
@Tag(name = "Common")
@RestController
@RequestMapping("/api/categories")
@RequiredArgsConstructor
public class CategoryController {

	private final CategoryService categoryService;

	@Operation(summary = "카테고리 트리 조회", description = "기본 카테고리 9종과 각 기본 카테고리에 속한 특화 카테고리를 돌려준다.")
	@GetMapping
	public ApiResponse<CommonCategoryListResponse> getCategories() {
		return ApiResponse.ok(categoryService.getCategoryTree());
	}
}
