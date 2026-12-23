package com.suseong01.bite.domain.review.facade;

import java.time.OffsetDateTime;
import java.util.List;

import org.springframework.stereotype.Component;

import com.suseong01.bite.domain.review.dto.ReviewBookmarkItem;
import com.suseong01.bite.domain.review.dto.ReviewMapArea;
import com.suseong01.bite.domain.review.dto.ReviewMapCluster;
import com.suseong01.bite.domain.review.dto.ReviewMapPins;
import com.suseong01.bite.domain.review.dto.ReviewMapSummary;
import com.suseong01.bite.domain.review.dto.ReviewPhotoCleanupResult;
import com.suseong01.bite.domain.review.dto.ReviewRatingStats;
import com.suseong01.bite.domain.review.dto.ReviewScoreBatchResult;
import com.suseong01.bite.domain.review.service.ReviewBookmarkService;
import com.suseong01.bite.domain.review.service.ReviewMapService;
import com.suseong01.bite.domain.review.service.ReviewPhotoCleanupService;
import com.suseong01.bite.domain.review.service.ReviewRatingStatService;
import com.suseong01.bite.domain.review.service.ReviewSpecialtyCategoryService;
import com.suseong01.bite.domain.review.service.ReviewerWeightService;
import com.suseong01.bite.domain.review.service.StoreScoreService;
import com.suseong01.bite.global.response.PageResponse;

import lombok.RequiredArgsConstructor;

/**
 * 다른 도메인(admin 배치, myp 북마크·리뷰 지도·평점 통계)이 쓰는 review 도메인의 공개 진입점.
 * 업무 규칙은 Service 에 있고 여기서는 전달만 한다. FUNC-RANKING-006, FUNC-RANKING-007, FUNC-COMMON-002
 * 배치 이력(batch_job_history) 기록과 실행 시점 결정은 호출하는 쪽이 한다.
 */
@Component
@RequiredArgsConstructor
public class ReviewFacade {

	private final ReviewerWeightService reviewerWeightService;
	private final StoreScoreService storeScoreService;
	private final ReviewSpecialtyCategoryService reviewSpecialtyCategoryService;
	private final ReviewBookmarkService reviewBookmarkService;
	private final ReviewMapService reviewMapService;
	private final ReviewRatingStatService reviewRatingStatService;
	private final ReviewPhotoCleanupService reviewPhotoCleanupService;

	/** 리뷰어 통계·분야 전문도·리뷰 반영도를 다시 계산해 저장한다. 실패하면 이전 결과가 유지된다 */
	public ReviewScoreBatchResult runReviewerWeight() {
		return reviewerWeightService.run();
	}

	/** 리뷰 반영도(review_weight)로 가게 가중 평점을 다시 계산해 store_score 에 저장한다 */
	public ReviewScoreBatchResult runStoreScore() {
		return storeScoreService.run();
	}

	/** 리뷰 다수결로 가게의 특화 카테고리를 보정한다(2차 보정). FUNC-COMMON-002 */
	public ReviewScoreBatchResult runSpecialtyCategory() {
		return reviewSpecialtyCategoryService.run();
	}

	/** 올린 지 24시간이 지난 미연결 사진을 S3 와 DB 에서 지운다. FUNC-REVIEW-002 */
	public ReviewPhotoCleanupResult runPhotoCleanup() {
		return reviewPhotoCleanupService.run();
	}

	/** 리뷰 북마크(멱등). 처음 북마크한 시각을 돌려준다. FUNC-MYP-005 */
	public OffsetDateTime addBookmark(Long memberId, Long reviewId) {
		return reviewBookmarkService.add(memberId, reviewId);
	}

	/** 리뷰 북마크 해제(멱등). FUNC-MYP-005 */
	public void removeBookmark(Long memberId, Long reviewId) {
		reviewBookmarkService.remove(memberId, reviewId);
	}

	/** 내가 북마크한 공개 리뷰 한 페이지. FUNC-MYP-005 */
	public PageResponse<ReviewBookmarkItem> findBookmarkPage(Long memberId, Integer page, Integer size) {
		return reviewBookmarkService.findPage(memberId, page, size);
	}

	/** 내 리뷰 지도의 지역 묶음. FUNC-MYP-010 */
	public List<ReviewMapCluster> findMapClusters(Long memberId, Integer year, Integer categoryId) {
		return reviewMapService.clusters(memberId, year, categoryId);
	}

	/** 내 리뷰 지도의 가게 핀. FUNC-MYP-006 */
	public ReviewMapPins findMapPins(Long memberId, ReviewMapArea area, Integer year, Integer categoryId) {
		return reviewMapService.pins(memberId, area, year, categoryId);
	}

	/** 내 리뷰 지도의 평균 별점 요약. FUNC-MYP-008 */
	public ReviewMapSummary findMapSummary(Long memberId, Integer year, Integer categoryId, Integer regionId) {
		return reviewMapService.summary(memberId, year, categoryId, regionId);
	}

	/** 내 평균 평점·별점 분포. FUNC-MYP-011 */
	public ReviewRatingStats findRatingStats(Long memberId) {
		return reviewRatingStatService.find(memberId);
	}
}
