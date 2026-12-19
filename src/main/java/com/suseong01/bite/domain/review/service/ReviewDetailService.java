package com.suseong01.bite.domain.review.service;

import java.math.BigDecimal;
import java.time.ZoneId;
import java.util.List;

import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.common.facade.CommonStorageFacade;
import com.suseong01.bite.domain.review.dto.ReviewCreateResponse;
import com.suseong01.bite.domain.review.dto.ReviewDetailResponse;
import com.suseong01.bite.domain.review.dto.ReviewDetailRow;
import com.suseong01.bite.domain.review.dto.ReviewPhotoRow;
import com.suseong01.bite.domain.review.dto.ReviewStatus;
import com.suseong01.bite.domain.review.exception.ReviewErrorCode;
import com.suseong01.bite.domain.review.mapper.ReviewMapper;
import com.suseong01.bite.domain.review.mapper.ReviewPhotoMapper;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.exception.GlobalErrorCode;

import lombok.RequiredArgsConstructor;

/**
 * 리뷰 상세 조회. 리뷰 확인 → 노출 규칙 → 메뉴·사진·전문 분야·북마크 조립. FUNC-REVIEW-003
 * 비회원도 쓰며, 로그인했을 때만 bookmarked·mine 을 채운다. 리뷰 수정 응답도 같은 형식이라 조립({@link #build})을 함께 쓴다.
 */
@Service
@RequiredArgsConstructor
public class ReviewDetailService {

	/** 한국 표준시. DB 벽시계 시각에 +09:00 을 붙일 때 쓴다 */
	private static final ZoneId KST = ZoneId.of("Asia/Seoul");
	private static final String ADMIN = "ADMIN";

	private final ReviewMapper reviewMapper;
	private final ReviewPhotoMapper reviewPhotoMapper;
	private final CommonStorageFacade storageFacade;

	/**
	 * @param memberId 로그인 회원 ID. 비회원이면 null
	 * @param role     로그인 회원의 권한(USER·ADMIN). 비회원이면 null
	 * @throws BusinessException {@code reviewId} 가 1 미만이면 {@link GlobalErrorCode#INVALID_INPUT}, 없는 리뷰·탈퇴 회원 리뷰·
	 *                           (작성자·관리자가 아닌 사람에게) 숨김 리뷰는 {@link ReviewErrorCode#REVIEW_NOT_FOUND}
	 */
	public ReviewDetailResponse get(Long memberId, String role, Long reviewId) {
		if (reviewId == null || reviewId < 1) {
			throw new BusinessException(GlobalErrorCode.INVALID_INPUT);
		}
		ReviewDetailRow row = reviewMapper.findDetailById(reviewId);
		if (row == null || !isVisibleTo(row, memberId, role)) {
			throw new BusinessException(ReviewErrorCode.REVIEW_NOT_FOUND);
		}
		return build(row, memberId);
	}

	/** 탈퇴 회원의 리뷰는 아무에게도 안 보이고, 숨김 리뷰는 작성자·관리자에게만 보인다 */
	private boolean isVisibleTo(ReviewDetailRow row, Long memberId, String role) {
		if (row.isMemberWithdrawn()) {
			return false;
		}
		if (row.getStatus() == ReviewStatus.VISIBLE) {
			return true;
		}
		return ADMIN.equals(role) || isMine(row, memberId);
	}

	/**
	 * 노출 규칙은 보지 않고 저장된 리뷰를 읽어 상세 응답을 만든다(수정 직후 응답용). 없으면 서버 오류다.
	 */
	public ReviewDetailResponse build(Long reviewId, Long memberId) {
		ReviewDetailRow row = reviewMapper.findDetailById(reviewId);
		if (row == null) {
			throw new BusinessException(GlobalErrorCode.INTERNAL_SERVER_ERROR);
		}
		return build(row, memberId);
	}

	private ReviewDetailResponse build(ReviewDetailRow row, Long memberId) {
		Long reviewId = row.getReviewId();
		List<String> menus = reviewMapper.findMenuNames(reviewId);
		List<ReviewCreateResponse.Photo> photos = reviewPhotoMapper.findByReviewId(reviewId).stream()
			.map(this::toPhoto)
			.toList();
		List<String> expertCategories = reviewMapper.findExpertCategoryNames(row.getMemberId());
		String profileImageUrl = row.getProfileImageKey() == null
			? null
			: storageFacade.toUrl(row.getProfileImageKey());
		// 비회원은 북마크 쿼리를 부르지 않는다
		boolean bookmarked = memberId != null && reviewMapper.existsBookmark(memberId, reviewId);

		return new ReviewDetailResponse(
			reviewId,
			row.getRating(),
			row.getContent(),
			menus,
			photos,
			row.getCreatedAt().atZone(KST).toOffsetDateTime(),
			new ReviewCreateResponse.Reviewer(row.getMemberId(), row.getNickname(), profileImageUrl,
				expertCategories),
			new ReviewCreateResponse.Store(row.getStoreId(), row.getStoreName()),
			row.getSpecialtyCategoryId(),
			row.getSpecialtyCategoryName(),
			row.getLocationVerifiedBy(),
			row.getStatus(),
			row.getUpdatedAt().atZone(KST).toOffsetDateTime(),
			weightOf(row),
			bookmarked,
			isMine(row, memberId));
	}

	/** 숨김 리뷰는 배치 반영에서 빠지므로 남아 있는 반영도 행이 있어도 null 로 내린다(API-REVIEW-004 비고) */
	private BigDecimal weightOf(ReviewDetailRow row) {
		return row.getStatus() == ReviewStatus.HIDDEN ? null : row.getWeight();
	}

	private boolean isMine(ReviewDetailRow row, Long memberId) {
		return memberId != null && memberId.equals(row.getMemberId());
	}

	private ReviewCreateResponse.Photo toPhoto(ReviewPhotoRow row) {
		return new ReviewCreateResponse.Photo(row.getId(), storageFacade.toUrl(row.getImageKey()), row.getSortOrder());
	}
}
