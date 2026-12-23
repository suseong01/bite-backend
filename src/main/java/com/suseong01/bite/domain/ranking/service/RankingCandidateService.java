package com.suseong01.bite.domain.ranking.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.suseong01.bite.domain.ranking.dto.RankingCandidateRow;
import com.suseong01.bite.domain.ranking.mapper.RankingMapper;

import lombok.RequiredArgsConstructor;

/**
 * 랭킹 후보 선정. FUNC-RANKING-001
 * 영업 중(휴업 포함)이고 점수가 있으며 반영 리뷰·리뷰어 수 기준을 넘는 가게만 고른다. 기준 미달·폐업 가게는 후보에서만 빠지고
 * 평점 표시는 그대로다. 후보를 테이블에 저장하지 않고 랭킹 산출의 입력으로만 넘기며, 후보가 없으면 빈 목록이다.
 */
@Service
@RequiredArgsConstructor
public class RankingCandidateService {

	private final RankingMapper mapper;
	private final RankingProperties props;

	public List<RankingCandidateRow> findCandidates() {
		return mapper.findCandidates(props.minReviewCount(), props.minReviewerCount());
	}
}
