package com.suseong01.bite.domain.common.dto;

import java.util.List;

import lombok.Builder;

/**
 * 지역 트리 노드. {@code level} 은 COUNTRY, SIDO, SIGUNGU. API-COMMON-002
 */
@Builder
public record CommonRegionNode(int regionId, String name, String level, List<CommonRegionNode> children) {

}
