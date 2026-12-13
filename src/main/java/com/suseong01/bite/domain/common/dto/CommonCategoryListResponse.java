package com.suseong01.bite.domain.common.dto;

import java.util.List;

import lombok.Builder;

/**
 * 카테고리 트리 응답 {@code data}. API-COMMON-001
 */
@Builder
public record CommonCategoryListResponse(List<CommonCategoryNode> items) {

}
