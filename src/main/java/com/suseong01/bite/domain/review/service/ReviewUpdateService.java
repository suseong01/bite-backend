package com.suseong01.bite.domain.review.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.common.facade.CommonFacade;
import com.suseong01.bite.domain.common.facade.CommonStorageFacade;
import com.suseong01.bite.domain.review.dto.ReviewDetailResponse;
import com.suseong01.bite.domain.review.dto.ReviewOwnerRow;
import com.suseong01.bite.domain.review.dto.ReviewUpdateInput;
import com.suseong01.bite.domain.review.dto.ReviewUpdateRequest;
import com.suseong01.bite.domain.review.exception.ReviewErrorCode;
import com.suseong01.bite.domain.review.mapper.ReviewPhotoMapper;
import com.suseong01.bite.domain.store.dto.StoreLocation;
import com.suseong01.bite.domain.store.facade.StoreFacade;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalErrorCode;
import com.suseong01.bite.global.security.MemberSanctionChecker;

import lombok.RequiredArgsConstructor;

/**
 * 리뷰 수정. 제재 → 입력 검증 → 본인 확인 → 특화 카테고리 → 사진 소유 → 저장(한 트랜잭션) → 커밋 후 S3 삭제 → 수정된 상세. FUNC-REVIEW-003
 * 위치 인증은 다시 하지 않는다. 숨김 처리된 내 리뷰와 폐업 가게의 내 리뷰도 고칠 수 있고 status 는 그대로다.
 * 가게 평점·반영도는 다음 새벽 배치에서 반영한다.
 */
@Service
@RequiredArgsConstructor
public class ReviewUpdateService {

	private final MemberSanctionChecker memberSanctionChecker;
	private final ReviewUpdateValidator validator;
	private final ReviewOwnerGuard ownerGuard;
	private final StoreFacade storeFacade;
	private final CommonFacade commonFacade;
	private final CommonStorageFacade storageFacade;
	private final ReviewPhotoMapper reviewPhotoMapper;
	private final ReviewUpdateWriter writer;
	private final ReviewDetailService detailService;

	/**
	 * @throws BusinessException {@code MEMBER_SANCTIONED}, {@code INVALID_INPUT}, {@code PHOTO_LIMIT_EXCEEDED},
	 *                           {@code REVIEW_NOT_FOUND}(없는·남의 숨김·탈퇴 회원 리뷰), {@code FORBIDDEN}(남의 공개 리뷰),
	 *                           {@code PHOTO_NOT_FOUND}
	 */
	public ReviewDetailResponse update(Long memberId, Long reviewId, ReviewUpdateRequest request) {
		if (memberSanctionChecker.isSanctioned(memberId)) {
			throw new BusinessException(GlobalErrorCode.MEMBER_SANCTIONED);
		}
		ReviewUpdateInput input = validator.validate(request);
		ReviewOwnerRow review = ownerGuard.requireOwned(memberId, reviewId);

		validateSpecialtyCategory(input.specialtyCategoryId(), review.getStoreId());
		checkPhotos(reviewId, memberId, review.getStoreId(), input.photoIds());

		List<String> removedKeys = writer.write(reviewId, memberId, review.getStoreId(), input);
		// writer 가 돌아온 시점에 DB 는 커밋됐다. S3 삭제는 실패해도 응답은 성공이다
		if (!removedKeys.isEmpty()) {
			storageFacade.deleteQuietly(removedKeys);
		}
		return detailService.build(reviewId, memberId);
	}

	/** 특화 카테고리는 이 가게의 기본 카테고리 아래에 있어야 한다. 없는 값이면 통과. 폐업 가게도 수정은 허용한다 */
	private void validateSpecialtyCategory(Integer specialtyCategoryId, Long storeId) {
		if (specialtyCategoryId == null) {
			return;
		}
		StoreLocation store = storeFacade.findLocation(storeId)
			.orElseThrow(() -> new BusinessException(ReviewErrorCode.STORE_NOT_FOUND));
		if (!commonFacade.isSpecialtyOf(specialtyCategoryId, store.getCategoryId())) {
			throw new BusinessException(GlobalErrorCode.INVALID_INPUT);
		}
	}

	/**
	 * 사진이 모두 "이 리뷰에 연결된 사진" 또는 "본인이 이 가게로 올린 미연결 사진"인지 본다. 하나라도 아니면 PHOTO_NOT_FOUND.
	 * 사진이 없으면 DB 를 부르지 않는다.
	 */
	private void checkPhotos(Long reviewId, Long memberId, Long storeId, List<Long> photoIds) {
		if (photoIds.isEmpty()) {
			return;
		}
		if (reviewPhotoMapper.findUpdatableIds(reviewId, memberId, storeId, photoIds).size() != photoIds.size()) {
			throw new BusinessException(ReviewErrorCode.PHOTO_NOT_FOUND);
		}
	}
}
