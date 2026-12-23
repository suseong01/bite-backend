package com.suseong01.bite.domain.review.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.common.facade.CommonFacade;
import com.suseong01.bite.domain.review.dto.ReviewScoreBatchResult;
import com.suseong01.bite.domain.review.dto.ReviewSpecialtyVoteRow;
import com.suseong01.bite.domain.review.mapper.ReviewSpecialtyMapper;
import com.suseong01.bite.domain.store.dto.StoreSpecialtyCorrection;
import com.suseong01.bite.domain.store.facade.StoreFacade;

import lombok.RequiredArgsConstructor;

/**
 * 리뷰 작성자가 고른 특화 카테고리의 다수결로 가게의 특화 카테고리를 보정한다(SPECIALTY_CATEGORY). FUNC-COMMON-002
 * 현재 기본 카테고리에서 허용되지 않는 선택은 분모에서도 뺀다. 기준 미달·동률이면 기존 값을 둔다.
 * 리뷰와 과거 랭킹은 바꾸지 않으며 가게 쓰기는 {@link StoreFacade}에 맡긴다.
 */
@Service
@RequiredArgsConstructor
public class ReviewSpecialtyCategoryService {

	private final ReviewSpecialtyMapper reviewSpecialtyMapper;
	private final CommonFacade commonFacade;
	private final StoreFacade storeFacade;
	private final ReviewSpecialtyProperties properties;

	public ReviewScoreBatchResult run() {
		Map<Long, List<ReviewSpecialtyVoteRow>> votesByStore = reviewSpecialtyMapper.findSpecialtyVotes().stream()
			.filter(row -> commonFacade.isSpecialtyOf(row.getSpecialtyCategoryId(), row.getCategoryId()))
			.collect(Collectors.groupingBy(ReviewSpecialtyVoteRow::getStoreId, LinkedHashMap::new,
				Collectors.toList()));

		List<StoreSpecialtyCorrection> corrections = votesByStore.values().stream()
			.map(this::decide)
			.filter(Objects::nonNull)
			.toList();
		int changed = corrections.isEmpty() ? 0 : storeFacade.applySpecialtyCorrections(corrections);
		return new ReviewScoreBatchResult(changed,
			"특화 카테고리 보정: 기준 충족 %d곳, 변경 %d곳".formatted(corrections.size(), changed));
	}

	/** @return 기준을 넘는 단독 1위가 없으면 {@code null} */
	private StoreSpecialtyCorrection decide(List<ReviewSpecialtyVoteRow> votes) {
		long total = votes.stream().mapToLong(ReviewSpecialtyVoteRow::getVoteCount).sum();
		int top = votes.stream().mapToInt(ReviewSpecialtyVoteRow::getVoteCount).max().orElse(0);
		List<ReviewSpecialtyVoteRow> leaders = votes.stream()
			.filter(row -> row.getVoteCount() == top)
			.toList();
		if (total < properties.minVotes() || leaders.size() != 1 || top * 100L < total * properties.minSharePercent()) {
			return null;
		}
		ReviewSpecialtyVoteRow leader = leaders.get(0);
		return new StoreSpecialtyCorrection(leader.getStoreId(), leader.getCategoryId(),
			leader.getSpecialtyCategoryId());
	}
}
