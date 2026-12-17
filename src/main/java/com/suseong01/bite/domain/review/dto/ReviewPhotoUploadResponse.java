package com.suseong01.bite.domain.review.dto;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * 리뷰 사진 업로드 응답. items 는 요청한 files 순서와 같다. API-REVIEW-001
 *
 * @param items 올린 사진 목록
 */
public record ReviewPhotoUploadResponse(List<Item> items) {

	/**
	 * 올린 사진 한 장.
	 *
	 * @param photoId     사진 ID. 리뷰 작성·수정의 photoIds 로 보낸다
	 * @param url         설정 도메인 + S3 키로 만든 전체 URL
	 * @param geoVerified 촬영 위치가 가게 반경 안이면 true. 위치 정보가 없거나 반경 밖, 가게 좌표 없음이면 false
	 * @param takenAt     EXIF 촬영 시각(+09:00). 없으면 null
	 */
	public record Item(Long photoId, String url, boolean geoVerified, OffsetDateTime takenAt) {
	}
}
