package com.suseong01.bite.domain.common.dto;

import lombok.Builder;

/**
 * 특화 카테고리. API-COMMON-001
 */
@Builder
public record CommonCategoryChild(int categoryId, String name) {

}
