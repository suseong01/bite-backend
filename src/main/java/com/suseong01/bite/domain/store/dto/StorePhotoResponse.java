package com.suseong01.bite.domain.store.dto;

import java.time.OffsetDateTime;

/**
 * 가게 사진 목록의 한 장. FUNC-STORE-017, API-STORE-006
 *
 * @param photoId   사진 ID
 * @param url       이미지 전체 URL(S3 키 + 설정 도메인)
 * @param reviewId  사진이 달린 리뷰 ID
 * @param sortOrder 리뷰 안에서의 순서(1~10)
 * @param createdAt 리뷰 작성 시각(+09:00)
 */
public record StorePhotoResponse(Long photoId, String url, Long reviewId, int sortOrder, OffsetDateTime createdAt) {
}
