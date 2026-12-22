/**
 * myp - 마이페이지 활동 요약 및 내 맛집·리뷰 지도 조합 (/api/me/wishes/**, /api/me/wish-lists/**, /api/me/pins, /api/me/review-bookmarks/**, /api/me/review-map/**, /api/me/rating-stats).
 * 담당 기능: FUNC-MYP-001~012
 * 소유 테이블: member_pin_color, wish_list, wish_list_item
 * 조합형 도메인: 핀 색상 외 데이터는 타 도메인 facade를 호출해 조합 (외부 facade 없음)
 */
package com.suseong01.bite.domain.myp;
