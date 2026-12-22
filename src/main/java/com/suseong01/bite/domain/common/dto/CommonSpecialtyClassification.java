package com.suseong01.bite.domain.common.dto;

/**
 * 상호명 분류 결과. FUNC-COMMON-002
 *
 * @param categoryId 특화 카테고리 ID. 정하지 못하면 {@code null}
 * @param held       후보가 갈려 보류했으면 {@code true}. 근거가 없는 것과 구분한다
 */
public record CommonSpecialtyClassification(Integer categoryId, boolean held) {
}
