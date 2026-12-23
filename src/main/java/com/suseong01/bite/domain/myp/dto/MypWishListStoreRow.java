package com.suseong01.bite.domain.myp.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 저장 목록에 담긴 가게 한 행(MyBatis 매핑). FUNC-MYP-012
 * wish_list_item ⨝ wish ⨝ store ⨝ category ⨝ region ⟕ store_score ⟕ review_photo 읽기 전용 조인.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class MypWishListStoreRow {

	private Long storeId;
	private String name;
	private String categoryName;
	private String regionName;
	private String roadAddress;
	private String jibunAddress;
	/** 위도. 좌표가 없는 가게는 null */
	private BigDecimal lat;
	private BigDecimal lng;
	/** 가중 평점. 리뷰가 없거나 배치 전이면 null */
	private BigDecimal weightedScore;
	/** 가장 최근 공개 리뷰 사진의 S3 키. 없으면 null */
	private String thumbnailKey;
	/** 저장된 TourAPI 대표사진. 없으면 null */
	private String tourImageUrl;
	private MypStoreStatus status;
	private Long wishId;
	private String reason;
	/** 이 목록에 담은 시각. DB 서버 벽시계(KST) */
	private LocalDateTime addedAt;

}
