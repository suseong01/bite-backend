package com.suseong01.bite.domain.review.dto;

import java.math.BigDecimal;

import com.suseong01.bite.domain.store.dto.StoreStatus;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

/**
 * 내 리뷰 목록의 한 행(MyBatis 매핑, review ⨝ member ⨝ store ⨝ category ⨝ region 읽기 전용 조인). FUNC-REVIEW-009
 * weight 는 채우지 않는다.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@SuperBuilder
public class ReviewMyRow extends ReviewListRow {

	private ReviewStatus status;
	/** 가게 기본 카테고리 이름 */
	private String categoryName;
	/** 서울은 구, 그 외는 상위 시도 */
	private String regionName;
	/** 동네 이름 계산용 지번 주소 */
	private String jibunAddress;
	/** 동네 이름 계산용 도로명 주소 */
	private String roadAddress;
	private StoreStatus storeStatus;
	/** 좌표 없는 가게면 null */
	private BigDecimal lat;
	private BigDecimal lng;

}
