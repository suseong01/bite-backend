package com.suseong01.bite.domain.store.dto;

/**
 * TourAPI 주변 음식점 한 곳. FUNC-STORE-008
 *
 * @param title      업소 이름
 * @param firstImage 대표사진 URL. 없으면 빈 문자열
 */
public record StoreTourPlace(String title, String firstImage) {
}
