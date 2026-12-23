package com.suseong01.bite.domain.store.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 가게 상세의 기본 정보와 평점 요약 한 행(MyBatis 매핑). 사진·배지·내 상태는 따로 조회해 붙인다. FUNC-STORE-008
 * {@code store_score} 행이 없으면 weightedScore·calculatedAt 은 null, 개수는 0 이다.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class StoreDetailRow {

	private Long storeId;
	private String name;
	private String categoryName;
	private String specialtyName;
	private String regionName;
	private String roadAddress;
	private String jibunAddress;
	private String phone;
	/** 카카오 매칭이 끝난(MATCHED) 가게만 값이 있다 */
	private String kakaoPlaceUrl;
	/** PENDING 이면 상세 조회 때 매칭한다(FUNC-STORE-012) */
	private StoreKakaoMatchStatus kakaoMatchStatus;
	/** TourAPI 대표사진. 없으면 null */
	private String imageUrl;
	/** TourAPI 를 정상 조회한 시각. null 이면 상세 조회 때 조회한다 */
	private LocalDateTime imageCheckedAt;
	private StoreStatus status;
	/** 폐업(CLOSED)일 때만 값이 있다 */
	private LocalDate closedAt;
	private BigDecimal lat;
	private BigDecimal lng;
	private BigDecimal weightedScore;
	private int reviewCount;
	private int reviewerCount;
	/** 마지막 배치 계산 시각(DB 벽시계, KST) */
	private LocalDateTime calculatedAt;

}
