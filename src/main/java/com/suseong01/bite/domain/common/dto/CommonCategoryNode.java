package com.suseong01.bite.domain.common.dto;

import java.util.List;

import lombok.Builder;

/**
 * 기본 카테고리 한 개와 그 아래 특화 카테고리. API-COMMON-001
 */
@Builder
public record CommonCategoryNode(int categoryId, String name, List<CommonCategoryChild> children) {

}
