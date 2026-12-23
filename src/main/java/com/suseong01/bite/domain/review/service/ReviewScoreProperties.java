package com.suseong01.bite.domain.review.service;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * 별점 가중치 계수. application.yml 의 bite-backend.score.* 를 담는다. FUNC-RANKING-006, FUNC-RANKING-007
 * 키 이름과 기본값은 FUNC-RANKING-006 "설정 키" 절을 따른다. 계수 값만 설정이고 공식의 모양은 코드가 정한다.
 *
 * @param shrinkageK 리뷰 수 보정 강도 k
 * @param priorWeight 사전 가중치 C (가게 임시 평균과 가게 가중 평점 공용)
 * @param minWeightedReviewCount 반영 리뷰가 이 건수 미만이면 가중하지 않은 별점 평균
 * @param weightCap 반영 가중치 상한
 */
@Validated
@ConfigurationProperties(prefix = "bite-backend.score")
public record ReviewScoreProperties(
	@NotNull @Positive Double shrinkageK,
	@NotNull @Positive Double priorWeight,
	@NotNull @Min(1) Integer minWeightedReviewCount,
	@NotNull @Positive Double weightCap,
	@NotNull @Valid Follower follower,
	@NotNull @Valid Discrimination discrimination,
	@NotNull @Valid Agreement agreement,
	@NotNull @Valid Bias bias,
	@NotNull @Valid Expertise expertise,
	@NotNull @Valid Burst burst) {

	/** 명세의 기본값. 테스트와 비교 기준용 */
	public static ReviewScoreProperties defaults() {
		return new ReviewScoreProperties(5.0, 5.0, 5, 4.0,
			new Follower(0.2, 2.0, 8.0),
			new Discrimination(2.0, 0.2, 1.0),
			new Agreement(0.8, 1.1, 5),
			new Bias(3.0, 2.0),
			new Expertise(0.5, 3.0, 10.0),
			new Burst(4.8, 3, 3, 2, 0.25));
	}

	/** 팔로워 보정 1 + maxBonus × S_f × S_n, S_f = min(1, log10(1+f)/countScale), S_n = n/(n+reviewHalfCount) */
	public record Follower(@NotNull @DecimalMin("0.0") Double maxBonus, @NotNull @Positive Double countScale,
		@NotNull @Positive Double reviewHalfCount) {

	}

	/** 변별력 D = clamp(s/σg, min, max), s² 계산에서 전체 분산에 주는 가중 priorWeight */
	public record Discrimination(@NotNull @Positive Double priorWeight, @NotNull @Positive Double min,
		@NotNull @Positive Double max) {

	}

	/** 합의 일치 A = clamp(.., min, max). 비교 리뷰가 minComparableCount 미만이면 1.0 */
	public record Agreement(@NotNull @Positive Double min, @NotNull @Positive Double max,
		@NotNull @Min(1) Integer minComparableCount) {

	}

	/** 성향 식의 사전 가중(3), 1바퀴에서 자기 리뷰를 뺀 w0 합의 최소값(미만이면 비교에서 제외) */
	public record Bias(@NotNull @Positive Double priorWeight,
		@NotNull @DecimalMin("0.0") Double minReferenceWeightSum) {

	}

	/** 분야 전문도 weight 범위와 경험 곡선 e^(-(n_eff-1)/timeConstant) */
	public record Expertise(@NotNull @Positive Double minWeight, @NotNull @Positive Double maxWeight,
		@NotNull @Positive Double timeConstant) {

	}

	/** 몰림 감쇠 B = 1 / (1 + decay × max(0, m - freeCount)) */
	public record Burst(@NotNull @Positive Double minRating, @NotNull @Min(0) Integer maxAuthorReviewCount,
		@NotNull @Min(0) Integer windowDays, @NotNull @Min(0) Integer freeCount,
		@NotNull @DecimalMin("0.0") Double decay) {

	}
}
