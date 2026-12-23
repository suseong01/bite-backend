package com.suseong01.bite.domain.store.service;

import java.time.ZoneId;
import java.util.List;

import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.common.facade.CommonFacade;
import com.suseong01.bite.domain.common.facade.CommonStorageFacade;
import com.suseong01.bite.domain.store.dto.StoreBadgesResponse;
import com.suseong01.bite.domain.store.dto.StoreDetailResponse;
import com.suseong01.bite.domain.store.dto.StoreDetailRow;
import com.suseong01.bite.domain.store.dto.StoreImageSource;
import com.suseong01.bite.domain.store.dto.StoreKakaoMatchStatus;
import com.suseong01.bite.domain.store.dto.StoreMyRow;
import com.suseong01.bite.domain.store.dto.StorePhotoCondition;
import com.suseong01.bite.domain.store.dto.StorePhotoRow;
import com.suseong01.bite.domain.store.exception.StoreErrorCode;
import com.suseong01.bite.domain.store.mapper.StoreDetailMapper;
import com.suseong01.bite.domain.store.mapper.StorePhotoMapper;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalErrorCode;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * 가게 상세. 기본 정보·평점 요약 → 리뷰 사진 10장 → 배지 → 로그인 회원의 my → 최근 본 가게 기록. FUNC-STORE-008
 * 쿼리 수가 고정이다(사진·배지·my 각각 한 번씩). 비회원도 쓰며, 로그인했을 때만 my 를 채우고 최근 본 가게에 기록한다.
 * 폐업 가게도 정상 응답이다.
 * 외부 API 는 처음 볼 때만 부른다. 카카오 매칭이 PENDING 인 가게(FUNC-STORE-012)와, 리뷰 사진이 없고 대표사진을
 * 아직 조회하지 않은 가게(TourAPI)다. 트랜잭션 밖에서 부른다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StoreDetailService {

	/** 상세에 싣는 대표 사진 수 */
	static final int PHOTO_LIMIT = 10;

	/** 한국 표준시. DB 벽시계 시각에 +09:00 을 붙일 때 쓴다 */
	private static final ZoneId KST = ZoneId.of("Asia/Seoul");

	private final StoreDetailMapper storeDetailMapper;
	private final StorePhotoMapper storePhotoMapper;
	private final StoreBadgeService badgeService;
	private final StoreRecentViewWriter recentViewWriter;
	private final CommonStorageFacade storageFacade;
	private final CommonFacade commonFacade;
	private final StoreKakaoMatchService kakaoMatchService;
	private final StoreImageService imageService;

	/**
	 * @param memberId 로그인 회원 ID. 비회원이면 null
	 * @throws BusinessException 가게 ID 가 1 미만이면 {@code INVALID_INPUT}, 없는 가게는
	 *                           {@link StoreErrorCode#STORE_NOT_FOUND}(폐업 가게는 조회된다)
	 */
	public StoreDetailResponse get(Long memberId, Long storeId) {
		if (storeId == null || storeId < 1) {
			throw new BusinessException(GlobalErrorCode.INVALID_INPUT);
		}
		StoreDetailRow row = storeDetailMapper.findDetail(storeId);
		if (row == null) {
			throw new BusinessException(StoreErrorCode.STORE_NOT_FOUND);
		}

		List<StoreDetailResponse.Photo> photos = storePhotoMapper
			.findPhotos(new StorePhotoCondition(storeId, 0, PHOTO_LIMIT)).stream()
			.map(this::toPhoto)
			.toList();
		StoreBadgesResponse badges = badgeService.findBadges(List.of(storeId)).get(storeId);
		StoreDetailResponse.My my = memberId == null ? null : toMy(storeDetailMapper.findMy(memberId, storeId));
		recordRecentView(memberId, storeId);
		String kakaoPlaceUrl = row.getKakaoMatchStatus() == StoreKakaoMatchStatus.PENDING
			? kakaoMatchService.match(row)
			: row.getKakaoPlaceUrl();
		String imageUrl = photos.isEmpty() ? imageService.find(row) : photos.getFirst().url();
		StoreImageSource imageSource = imageUrl == null ? null
			: photos.isEmpty() ? StoreImageSource.TOUR_API : StoreImageSource.REVIEW;

		return new StoreDetailResponse(
			row.getStoreId(),
			row.getName(),
			row.getCategoryName(),
			row.getSpecialtyName(),
			row.getRegionName(),
			commonFacade.findAreaName(row.getJibunAddress(), row.getRoadAddress()),
			row.getRoadAddress(),
			row.getJibunAddress(),
			row.getPhone(),
			kakaoPlaceUrl,
			row.getStatus(),
			row.getClosedAt(),
			row.getLat(),
			row.getLng(),
			photos,
			imageUrl,
			imageSource,
			new StoreDetailResponse.Score(
				row.getWeightedScore(),
				row.getReviewCount(),
				row.getReviewerCount(),
				row.getCalculatedAt() == null ? null : row.getCalculatedAt().atZone(KST).toOffsetDateTime()),
			badges,
			my);
	}

	/**
	 * 로그인 회원이 보면 최근 본 가게에 기록한다. 기록에 실패해도 상세 응답은 성공이어야 하므로 예외를 삼키고 로그만 남긴다.
	 * 회원·가게 정보는 로그에 남기지 않는다.
	 */
	private void recordRecentView(Long memberId, Long storeId) {
		if (memberId == null) {
			return;
		}
		try {
			recentViewWriter.record(memberId, storeId);
		} catch (RuntimeException e) {
			log.warn("최근 본 가게 기록에 실패했습니다. ({})", e.getClass().getSimpleName());
		}
	}

	private StoreDetailResponse.Photo toPhoto(StorePhotoRow row) {
		return new StoreDetailResponse.Photo(row.getPhotoId(), storageFacade.toUrl(row.getImageKey()),
			row.getReviewId());
	}

	/** 찜도 리뷰도 없으면 매퍼가 null 을 돌려주므로 "둘 다 없음" 으로 만든다. 회원이면 my 자체는 null 이 아니다 */
	private StoreDetailResponse.My toMy(StoreMyRow row) {
		if (row == null) {
			return new StoreDetailResponse.My(false, null, false, null);
		}
		return new StoreDetailResponse.My(row.getWishId() != null, row.getWishId(), row.getReviewId() != null,
			row.getReviewId());
	}
}
