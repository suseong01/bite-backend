package com.suseong01.bite.domain.review.dto;

import java.util.List;

/**
 * 핀 목록과 잘림 여부. FUNC-MYP-006
 */
public record ReviewMapPins(List<ReviewMapPin> items, boolean truncated) {
}
