package com.suseong01.bite.domain.review.service;

import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.common.facade.CommonFacade;
import com.suseong01.bite.domain.common.facade.CommonStorageFacade;
import com.suseong01.bite.domain.review.dto.LocationVerifiedBy;
import com.suseong01.bite.domain.review.dto.ReviewAttachablePhotoRow;
import com.suseong01.bite.domain.review.dto.ReviewCreateInput;
import com.suseong01.bite.domain.review.dto.ReviewCreateRequest;
import com.suseong01.bite.domain.review.dto.ReviewCreateResponse;
import com.suseong01.bite.domain.review.dto.ReviewCreatedRow;
import com.suseong01.bite.domain.review.dto.ReviewInsertRow;
import com.suseong01.bite.domain.review.dto.ReviewPhotoRow;
import com.suseong01.bite.domain.review.exception.ReviewErrorCode;
import com.suseong01.bite.domain.review.mapper.ReviewMapper;
import com.suseong01.bite.domain.review.mapper.ReviewPhotoMapper;
import com.suseong01.bite.domain.store.dto.StoreLocation;
import com.suseong01.bite.domain.store.dto.StoreStatus;
import com.suseong01.bite.domain.store.facade.StoreFacade;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalErrorCode;
import com.suseong01.bite.global.security.MemberSanctionChecker;

import lombok.RequiredArgsConstructor;

/**
 * 리뷰 작성. 제재 → 입력 검증 → 가게 → 특화 카테고리 → 사진 → 위치 인증 → 저장(한 트랜잭션) → 응답 조립. FUNC-REVIEW-001
 * 저장 전 단계에서 하나라도 실패하면 아무것도 저장하지 않는다. 현재 위치 좌표는 판정에만 쓰고 저장·로그에 남기지 않는다.
 */
@Service
@RequiredArgsConstructor
public class ReviewCreateService {

	/** 한국 표준시. DB 벽시계 시각에 +09:00 을 붙일 때 쓴다 */
	private static final ZoneId KST = ZoneId.of("Asia/Seoul");

	private final MemberSanctionChecker memberSanctionChecker;
	private final ReviewCreateValidator validator;
	private final StoreFacade storeFacade;
	private final CommonFacade commonFacade;
	private final CommonStorageFacade storageFacade;
	private final LocationVerificationService locationVerificationService;
	private final ReviewCreateWriter writer;
	private final ReviewMapper reviewMapper;
	private final ReviewPhotoMapper reviewPhotoMapper;

	public ReviewCreateResponse create(Long memberId, Long storeId, ReviewCreateRequest request) {
		if (memberSanctionChecker.isSanctioned(memberId)) {
			throw new BusinessException(GlobalErrorCode.MEMBER_SANCTIONED);
		}
		ReviewCreateInput input = validator.validate(request);

		StoreLocation store = findReviewableStore(storeId);
		validateSpecialtyCategory(input.specialtyCategoryId(), store);

		boolean hasGeoVerifiedPhoto = checkPhotos(memberId, storeId, input.photoIds());
		LocationVerifiedBy verifiedBy = locationVerificationService.verify(store, input.location(),
			hasGeoVerifiedPhoto);

		ReviewInsertRow row = ReviewInsertRow.builder()
			.memberId(memberId)
			.storeId(storeId)
			.rating(input.rating())
			.content(input.content())
			.specialtyCategoryId(input.specialtyCategoryId())
			.locationVerifiedBy(verifiedBy)
			.build();
		Long reviewId = writer.write(row, input.menus(), input.photoIds());

		return buildResponse(reviewId);
	}

	/** 없는 가게는 STORE_NOT_FOUND, 폐업은 STORE_CLOSED. 휴업(SUSPENDED)은 영업 중과 같게 본다 */
	private StoreLocation findReviewableStore(Long storeId) {
		StoreLocation store = storeFacade.findLocation(storeId)
			.orElseThrow(() -> new BusinessException(ReviewErrorCode.STORE_NOT_FOUND));
		if (store.getStatus() == StoreStatus.CLOSED) {
			throw new BusinessException(ReviewErrorCode.STORE_CLOSED);
		}
		return store;
	}

	/** 특화 카테고리는 이 가게의 기본 카테고리 아래에 있어야 한다. 없는 값이면 통과 */
	private void validateSpecialtyCategory(Integer specialtyCategoryId, StoreLocation store) {
		if (specialtyCategoryId != null && !commonFacade.isSpecialtyOf(specialtyCategoryId, store.getCategoryId())) {
			throw new BusinessException(GlobalErrorCode.INVALID_INPUT);
		}
	}

	/**
	 * 사진이 모두 본인이 이 가게로 올린 미연결 사진인지 본다. 하나라도 아니면 PHOTO_NOT_FOUND.
	 * 사진이 없으면 DB 를 부르지 않는다.
	 *
	 * @return 사진 중 촬영 위치가 반경 안(geo_verified)인 것이 있는지
	 */
	private boolean checkPhotos(Long memberId, Long storeId, List<Long> photoIds) {
		if (photoIds.isEmpty()) {
			return false;
		}
		List<ReviewAttachablePhotoRow> attachable = reviewPhotoMapper.findAttachable(memberId, storeId, photoIds);
		if (attachable.size() != photoIds.size()) {
			throw new BusinessException(ReviewErrorCode.PHOTO_NOT_FOUND);
		}
		return attachable.stream().anyMatch(ReviewAttachablePhotoRow::isGeoVerified);
	}

	/** 저장한 리뷰를 다시 읽어 응답을 만든다. 저장 트랜잭션이 끝난 뒤에 읽는다 */
	private ReviewCreateResponse buildResponse(Long reviewId) {
		ReviewCreatedRow created = Optional.ofNullable(reviewMapper.findCreatedById(reviewId))
			.orElseThrow(() -> new BusinessException(GlobalErrorCode.INTERNAL_SERVER_ERROR));
		List<String> menus = reviewMapper.findMenuNames(reviewId);
		List<ReviewCreateResponse.Photo> photos = reviewPhotoMapper.findByReviewId(reviewId).stream()
			.map(this::toPhoto)
			.toList();
		List<String> expertCategories = reviewMapper.findExpertCategoryNames(created.getMemberId());
		String profileImageUrl = created.getProfileImageKey() == null
			? null
			: storageFacade.toUrl(created.getProfileImageKey());

		return new ReviewCreateResponse(
			created.getReviewId(),
			created.getRating(),
			created.getContent(),
			menus,
			photos,
			created.getCreatedAt().atZone(KST).toOffsetDateTime(),
			new ReviewCreateResponse.Reviewer(created.getMemberId(), created.getNickname(), profileImageUrl,
				expertCategories),
			new ReviewCreateResponse.Store(created.getStoreId(), created.getStoreName()),
			created.getSpecialtyCategoryId(),
			created.getLocationVerifiedBy());
	}

	private ReviewCreateResponse.Photo toPhoto(ReviewPhotoRow row) {
		return new ReviewCreateResponse.Photo(row.getId(), storageFacade.toUrl(row.getImageKey()), row.getSortOrder());
	}
}
