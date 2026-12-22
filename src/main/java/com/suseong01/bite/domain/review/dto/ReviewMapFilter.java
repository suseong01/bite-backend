package com.suseong01.bite.domain.review.dto;

import java.time.LocalDateTime;

/**
 * 내 리뷰 지도의 묶음·핀·요약이 함께 쓰는 대상 조건. 셋의 결과 집합이 같아야 한다. FUNC-MYP-006·008·010
 *
 * @param createdFrom 연도 필터의 시작(포함, KST 벽시계). 연도가 없으면 null
 * @param createdTo   연도 필터의 끝(제외). createdFrom 과 함께 null
 */
public record ReviewMapFilter(Long memberId, LocalDateTime createdFrom, LocalDateTime createdTo, Integer categoryId) {
}
