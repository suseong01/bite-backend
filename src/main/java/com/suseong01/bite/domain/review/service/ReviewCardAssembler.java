package com.suseong01.bite.domain.review.service;

import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.suseong01.bite.domain.common.facade.CommonStorageFacade;
import com.suseong01.bite.domain.review.dto.ReviewCard;
import com.suseong01.bite.domain.review.dto.ReviewCreateResponse;
import com.suseong01.bite.domain.review.dto.ReviewExpertRow;
import com.suseong01.bite.domain.review.dto.ReviewListPhotoRow;
import com.suseong01.bite.domain.review.dto.ReviewListRow;
import com.suseong01.bite.domain.review.dto.ReviewMenuRow;
import com.suseong01.bite.domain.review.mapper.ReviewListMapper;

import lombok.RequiredArgsConstructor;

/**
 * 목록 행에 메뉴·사진·리뷰어 전문 분야를 붙여 reviewCard 를 만든다.
 * 리뷰 수와 관계없이 종류마다 쿼리 하나만 쓰고(N+1 방지), 행이 없으면 쿼리를 부르지 않는다(빈 {@code IN ()} 은 SQL 오류).
 * FUNC-REVIEW-005, FUNC-REVIEW-006, FUNC-REVIEW-008, FUNC-REVIEW-009
 */
@Component
@RequiredArgsConstructor
public class ReviewCardAssembler {

	/** 한국 표준시. DB 벽시계 시각에 +09:00 을 붙일 때 쓴다 */
	private static final ZoneId KST = ZoneId.of("Asia/Seoul");

	private final ReviewListMapper reviewListMapper;
	private final CommonStorageFacade storageFacade;

	/** 리뷰 ID → 카드. 순서는 호출하는 쪽의 행 순서를 쓴다 */
	public Map<Long, ReviewCard> assemble(List<? extends ReviewListRow> rows) {
		if (rows.isEmpty()) {
			return Map.of();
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
		return rows.stream()
			.map(row -> toCard(row, menus, photos, experts))
			.collect(Collectors.toMap(ReviewCard::reviewId, Function.identity()));
	}

	/** 행들 중 이 회원이 북마크한 리뷰 ID. 비회원(null)이거나 행이 없으면 쿼리를 부르지 않는다 */
	public Set<Long> findBookmarked(Long memberId, List<? extends ReviewListRow> rows) {
		if (memberId == null || rows.isEmpty()) {
			return Set.of();
		}
		List<Long> reviewIds = rows.stream().map(ReviewListRow::getReviewId).toList();
		return new HashSet<>(reviewListMapper.findBookmarkedReviewIds(memberId, reviewIds));
	}

	private ReviewCard toCard(ReviewListRow row, Map<Long, List<String>> menus,
		Map<Long, List<ReviewCreateResponse.Photo>> photos, Map<Long, List<String>> experts) {
		String profileImageUrl = row.getProfileImageKey() == null
			? null
			: storageFacade.toUrl(row.getProfileImageKey());
		return new ReviewCard(
			row.getReviewId(),
			row.getRating(),
			row.getContent(),
			menus.getOrDefault(row.getReviewId(), List.of()),
			photos.getOrDefault(row.getReviewId(), List.of()),
			row.getCreatedAt().atZone(KST).toOffsetDateTime(),
			new ReviewCreateResponse.Reviewer(row.getMemberId(), row.getNickname(), profileImageUrl,
				experts.getOrDefault(row.getMemberId(), List.of())),
			new ReviewCreateResponse.Store(row.getStoreId(), row.getStoreName()));
	}

	private ReviewCreateResponse.Photo toPhoto(ReviewListPhotoRow row) {
		return new ReviewCreateResponse.Photo(row.getPhotoId(), storageFacade.toUrl(row.getImageKey()),
			row.getSortOrder());
	}
}
