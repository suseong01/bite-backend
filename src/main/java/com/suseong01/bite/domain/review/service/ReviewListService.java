package com.suseong01.bite.domain.review.service;

import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.common.facade.CommonStorageFacade;
import com.suseong01.bite.domain.review.dto.ReviewCreateResponse;
import com.suseong01.bite.domain.review.dto.ReviewExpertRow;
import com.suseong01.bite.domain.review.dto.ReviewListCondition;
import com.suseong01.bite.domain.review.dto.ReviewListItem;
import com.suseong01.bite.domain.review.dto.ReviewListPhotoRow;
import com.suseong01.bite.domain.review.dto.ReviewListRow;
import com.suseong01.bite.domain.review.dto.ReviewMenuRow;
import com.suseong01.bite.domain.review.exception.ReviewErrorCode;
import com.suseong01.bite.domain.review.mapper.ReviewListMapper;
import com.suseong01.bite.domain.store.facade.StoreFacade;
import com.suseong01.bite.global.exception.BusinessException;
import com.suseong01.bite.global.response.PageResponse;

import lombok.RequiredArgsConstructor;

/**
 * 가게별 리뷰 목록. 가게 확인 → 입력 검증 → 한 페이지 조회 → 메뉴·사진·전문 분야·북마크를 한 번씩 조회해 붙이기. FUNC-REVIEW-005
 * 리뷰 수와 관계없이 쿼리 수가 고정이다(N+1 방지). 비회원도 쓰며, 로그인했을 때만 bookmarked·mine 을 채운다.
 */
@Service
@RequiredArgsConstructor
public class ReviewListService {

	/** 한국 표준시. DB 벽시계 시각에 +09:00 을 붙일 때 쓴다 */
	private static final ZoneId KST = ZoneId.of("Asia/Seoul");

	private final StoreFacade storeFacade;
	private final ReviewListValidator validator;
	private final ReviewListMapper reviewListMapper;
	private final CommonStorageFacade storageFacade;

	/**
	 * @param memberId 로그인 회원 ID. 비회원이면 null
	 * @param sort     예: {@code weight,desc}. 없으면 {@code createdAt,desc}
	 * @param page     없으면 0
	 * @param size     없으면 20
	 * @throws BusinessException 없는 가게는 {@link ReviewErrorCode#STORE_NOT_FOUND}(폐업 가게는 조회된다),
	 *                           정렬·페이지 오류는 {@code INVALID_SORT}·{@code INVALID_INPUT}
	 */
	public PageResponse<ReviewListItem> list(Long memberId, Long storeId, String sort, Integer page, Integer size) {
		// 명세 흐름 순서: 가게 존재 확인 → 입력 검증
		storeFacade.findLocation(storeId).orElseThrow(() -> new BusinessException(ReviewErrorCode.STORE_NOT_FOUND));
		ReviewListCondition condition = validator.validate(storeId, memberId, sort, page, size);

		List<ReviewListRow> rows = reviewListMapper.findPage(condition.storeId(), condition.sortField(),
			condition.sortDirection(), condition.offset(), condition.size());
		long totalCount = reviewListMapper.countByStore(condition.storeId());
		if (rows.isEmpty()) {
			// 빈 IN () 은 SQL 오류라 부가 정보 쿼리를 부르지 않는다
			return PageResponse.of(List.of(), condition.page(), condition.size(), totalCount);
		}

		List<Long> reviewIds = rows.stream().map(ReviewListRow::getReviewId).toList();
		List<Long> memberIds = rows.stream().map(ReviewListRow::getMemberId).distinct().toList();
		Map<Long, List<String>> menus = reviewListMapper.findMenus(reviewIds).stream()
			.collect(Collectors.groupingBy(ReviewMenuRow::getReviewId,
				Collectors.mapping(ReviewMenuRow::getMenuName, Collectors.toList())));
		Map<Long, List<ReviewCreateResponse.Photo>> photos = reviewListMapper.findPhotos(reviewIds).stream()
			.collect(Collectors.groupingBy(ReviewListPhotoRow::getReviewId,
				Collectors.mapping(this::toPhoto, Collectors.toList())));
		Map<Long, List<String>> experts = reviewListMapper.findExperts(memberIds).stream()
			.collect(Collectors.groupingBy(ReviewExpertRow::getMemberId,
				Collectors.mapping(ReviewExpertRow::getCategoryName, Collectors.toList())));
		// 비회원은 북마크 쿼리를 부르지 않는다
		Set<Long> bookmarked = memberId == null
			? Set.of()
			: new HashSet<>(reviewListMapper.findBookmarkedReviewIds(memberId, reviewIds));

		List<ReviewListItem> items = rows.stream()
			.map(row -> toItem(row, memberId, menus, photos, experts, bookmarked))
			.toList();
		return PageResponse.of(items, condition.page(), condition.size(), totalCount);
	}

	private ReviewListItem toItem(ReviewListRow row, Long memberId, Map<Long, List<String>> menus,
		Map<Long, List<ReviewCreateResponse.Photo>> photos, Map<Long, List<String>> experts, Set<Long> bookmarked) {
		String profileImageUrl = row.getProfileImageKey() == null
			? null
			: storageFacade.toUrl(row.getProfileImageKey());
		return new ReviewListItem(
			row.getReviewId(),
			row.getRating(),
			row.getContent(),
			menus.getOrDefault(row.getReviewId(), List.of()),
			photos.getOrDefault(row.getReviewId(), List.of()),
			row.getCreatedAt().atZone(KST).toOffsetDateTime(),
			new ReviewCreateResponse.Reviewer(row.getMemberId(), row.getNickname(), profileImageUrl,
				experts.getOrDefault(row.getMemberId(), List.of())),
			new ReviewCreateResponse.Store(row.getStoreId(), row.getStoreName()),
			row.getWeight(),
			bookmarked.contains(row.getReviewId()),
			memberId != null && memberId.equals(row.getMemberId()));
	}

	private ReviewCreateResponse.Photo toPhoto(ReviewListPhotoRow row) {
		return new ReviewCreateResponse.Photo(row.getPhotoId(), storageFacade.toUrl(row.getImageKey()),
			row.getSortOrder());
	}
}
