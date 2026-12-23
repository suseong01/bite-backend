/**
 * review - 방문 검증 기반 리뷰 및 리뷰어 신뢰도·가중 평점 집계 (/api/reviews/**, /api/review-photos, /api/stores/{storeId}/reviews, /api/me/reviews).
 * 담당 기능: FUNC-REVIEW-001~011
 * 소유 테이블: review, review_menu, review_photo, review_like, review_report, review_bookmark, reviewer_stat, reviewer_expertise, review_weight, store_score, store_score_history
 * 배치 소유: REVIEWER_WEIGHT, STORE_SCORE, PHOTO_CLEANUP, SPECIALTY_CATEGORY (facade로 admin에 공개)
 */
package com.suseong01.bite.domain.review;
