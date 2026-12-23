package com.suseong01.bite.domain.common.dto;

import java.util.List;

import lombok.Builder;

/**
 * 지역 트리 응답 {@code data}. 최상위는 항상 전국 1개. API-COMMON-002
 */
@Builder
public record CommonRegionListResponse(List<CommonRegionNode> items) {

}
