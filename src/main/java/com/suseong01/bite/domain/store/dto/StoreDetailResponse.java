package com.suseong01.bite.domain.store.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * 가게 상세 응답. FUNC-STORE-008, API-STORE-005
 *
 * @param storeId       가게 ID
 * @param name          가게 이름
 * @param categoryName  기본 카테고리
 * @param specialtyName 특화 카테고리. 없으면 null
 * @param regionName    서울은 가게가 속한 구, 그 외는 상위 시도 이름
 * @param areaName      동네 이름(FUNC-COMMON-004). 뽑지 못하면 null
 * @param roadAddress   도로명 주소
 * @param jibunAddress  지번 주소
 * @param phone         전화번호. 없으면 null
 * @param kakaoPlaceUrl 카카오 장소 링크. 카카오 매칭이 끝난 가게만 값이 있다
 * @param status        OPEN, SUSPENDED(휴업), CLOSED
 * @param closedAt      폐업일. 폐업이 아니면 null
 * @param lat           위도 소수 7자리. 좌표가 없으면 null
 * @param lng           경도 소수 7자리. 좌표가 없으면 null
 * @param photos        대표 리뷰 사진 최대 10장, 최신 리뷰순. 없으면 []
 * @param imageUrl      가게 대표사진. 리뷰 사진 첫 장, 없으면 TourAPI 사진, 둘 다 없으면 null
 * @param imageSource   imageUrl 의 출처. imageUrl 이 null 이면 null
 * @param score         평점 요약
 * @param badges        가게 카드의 badges 와 같은 구조
 * @param my            로그인 회원의 찜·리뷰 상태. 비회원이면 null
 */
public record StoreDetailResponse(
	Long storeId,
	String name,
	String categoryName,
	String specialtyName,
	String regionName,
	String areaName,
	String roadAddress,
	String jibunAddress,
	String phone,
	String kakaoPlaceUrl,
	StoreStatus status,
	LocalDate closedAt,
	BigDecimal lat,
	BigDecimal lng,
	List<Photo> photos,
	String imageUrl,
	StoreImageSource imageSource,
	Score score,
	StoreBadgesResponse badges,
	My my) {

	/** 대표 리뷰 사진 {@code {photoId, url, reviewId}} */
	public record Photo(Long photoId, String url, Long reviewId) {
	}

	/**
	 * 평점 요약.
	 *
	 * @param weightedScore 가중 평점(소수 셋째 자리). 반영 리뷰 5건 미만이면 가중하지 않은 평균. 리뷰가 없으면 null
	 * @param reviewCount   리뷰 수. 배치 계산 전이면 0
	 * @param reviewerCount 리뷰어 수. 배치 계산 전이면 0
	 * @param calculatedAt  마지막 배치 계산 시각(+09:00). 배치 전이면 null
	 */
	public record Score(BigDecimal weightedScore, int reviewCount, int reviewerCount, OffsetDateTime calculatedAt) {
	}

	/**
	 * 로그인 회원의 이 가게에 대한 상태.
	 *
	 * @param wished   가고 싶은 곳에 저장했는지
	 * @param wishId   저장했으면 ID(메모 수정·삭제에 사용), 아니면 null
	 * @param reviewed 이 가게에 리뷰를 썼는지(숨김 포함)
	 * @param reviewId 쓴 리뷰 ID, 아니면 null
	 */
	public record My(boolean wished, Long wishId, boolean reviewed, Long reviewId) {
	}
}
