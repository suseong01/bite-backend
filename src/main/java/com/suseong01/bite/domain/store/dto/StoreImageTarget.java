package com.suseong01.bite.domain.store.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 대표사진을 정하는 데 필요한 가게 값(MyBatis 매핑). FUNC-STORE-008
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class StoreImageTarget {

	private Long storeId;
	private String name;
	private StoreStatus status;
	private BigDecimal lat;
	private BigDecimal lng;
	/** TourAPI 대표사진. 없으면 null */
	private String imageUrl;
	/** TourAPI 를 정상 조회한 시각. null 이면 아직 조회하지 않았다 */
	private LocalDateTime imageCheckedAt;

}
