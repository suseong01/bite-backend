package com.suseong01.bite.domain.review.mapper;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.suseong01.bite.domain.review.dto.ReviewFollowerCountRow;
import com.suseong01.bite.domain.review.dto.ReviewScoreInputRow;
import com.suseong01.bite.domain.review.dto.ReviewStoreScoreAggregateRow;
import com.suseong01.bite.domain.review.dto.ReviewStoreScoreUpsertRow;
import com.suseong01.bite.domain.review.dto.ReviewWeightUpsertRow;
import com.suseong01.bite.domain.review.dto.ReviewerExpertiseUpsertRow;
import com.suseong01.bite.domain.review.dto.ReviewerStatUpsertRow;

/**
 * 별점 가중치 배치 결과 테이블(reviewer_stat, reviewer_expertise, review_weight, store_score) 접근.
 * FUNC-RANKING-006, FUNC-RANKING-007
 * 배치는 전체를 다시 계산하므로 목록을 한 번에 읽는다(회원·리뷰 단위 N+1 없음). member·store·member_follow 는 읽기 전용 조인이다.
 */
@Mapper
public interface ReviewScoreMapper {

	/** 반영 리뷰(VISIBLE, 작성자 ACTIVE) 전체 */
	List<ReviewScoreInputRow> findCountedReviews();

	/** 회원별 팔로워 수. ACTIVE 이고 반영 리뷰를 1건 이상 쓴 팔로워만 센다 */
	List<ReviewFollowerCountRow> findFollowerCounts();

	void upsertReviewerStats(@Param("rows") List<ReviewerStatUpsertRow> rows,
		@Param("calculatedAt") LocalDateTime calculatedAt);

	void upsertReviewerExpertise(@Param("rows") List<ReviewerExpertiseUpsertRow> rows,
		@Param("calculatedAt") LocalDateTime calculatedAt);

	void upsertReviewWeights(@Param("rows") List<ReviewWeightUpsertRow> rows,
		@Param("calculatedAt") LocalDateTime calculatedAt);

	/** 이번 실행에서 갱신되지 않은(calculated_at 이 이전인) 행을 세 테이블에서 지운다 */
	void deleteStaleReviewerStats(@Param("runAt") LocalDateTime runAt);

	void deleteStaleReviewerExpertise(@Param("runAt") LocalDateTime runAt);

	void deleteStaleReviewWeights(@Param("runAt") LocalDateTime runAt);

	/** 반영 리뷰 전체의 별점 평균 μg. 반영 리뷰가 없으면 null */
	Double findCountedReviewAverage();

	/** 반영 리뷰를 가게별로 집계. 건수·단순 평균은 전체, 가중치 합은 review_weight 가 있는 리뷰만 */
	List<ReviewStoreScoreAggregateRow> findStoreScoreAggregates();

	void upsertStoreScores(@Param("rows") List<ReviewStoreScoreUpsertRow> rows,
		@Param("calculatedAt") LocalDateTime calculatedAt);

	void deleteStaleStoreScores(@Param("runAt") LocalDateTime runAt);

	/** 같은 가게의 리뷰 쓰기를 한 줄로 세운다. 트랜잭션에서 가장 먼저 불러야 뒤의 집계가 먼저 커밋된 리뷰를 본다 */
	Long lockStore(@Param("storeId") Long storeId);

	/** 한 가게의 반영 리뷰 집계. 반영 리뷰가 없으면 null */
	ReviewStoreScoreAggregateRow findStoreScoreAggregate(@Param("storeId") Long storeId);

	void deleteStoreScore(@Param("storeId") Long storeId);

}
