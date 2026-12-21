package com.suseong01.bite.domain.review.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.suseong01.bite.domain.review.dto.ReviewScoreInputRow;
import com.suseong01.bite.domain.review.dto.ReviewWeightUpsertRow;
import com.suseong01.bite.domain.review.dto.ReviewerExpertiseUpsertRow;
import com.suseong01.bite.domain.review.dto.ReviewerStatUpsertRow;
import com.suseong01.bite.domain.review.dto.ReviewerWeightResult;

/**
 * 리뷰어 가중치 계산(DB 없음). FUNC-RANKING-006 AC-RANKING-006-01~03, 05, 07~10
 */
class ReviewerWeightCalculatorTest {

	private static final LocalDateTime T0 = LocalDateTime.of(2026, 12, 1, 12, 0);

	private final ReviewerWeightCalculator calculator = new ReviewerWeightCalculator(ReviewScoreProperties.defaults());

	private long nextReviewId = 1;

	private ReviewScoreInputRow review(long member, long store, int category, double rating, LocalDateTime at) {
		return ReviewScoreInputRow.builder().reviewId(nextReviewId++).memberId(member).storeId(store)
			.categoryId(category).rating(rating).createdAt(at).build();
	}

	private ReviewerStatUpsertRow stat(ReviewerWeightResult result, long member) {
		return result.stats().stream().filter(s -> s.getMemberId() == member).findFirst().orElseThrow();
	}

	private Map<Long, ReviewWeightUpsertRow> weightsById(ReviewerWeightResult result) {
		Map<Long, ReviewWeightUpsertRow> map = new HashMap<>();
		result.weights().forEach(w -> map.put(w.getReviewId(), w));
		return map;
	}

	@Test
	@DisplayName("반영 리뷰가 없으면 빈 결과다")
	void empty() {
		ReviewerWeightResult result = calculator.calculate(List.of(), Map.of());

		assertThat(result.globalAverage()).isNull();
		assertThat(result.stats()).isEmpty();
		assertThat(result.weights()).isEmpty();
	}

	@Test
	@DisplayName("AC-006-01: 리뷰 1건뿐인 회원의 보정 평균은 그 별점보다 전체 평균에 가깝다")
	void shrunkAverageMovesToGlobal() {
		List<ReviewScoreInputRow> reviews = new ArrayList<>();
		for (long m = 1; m <= 10; m++) {
			reviews.add(review(m, m, 1, 3.0, T0));
		}
		reviews.add(review(11, 11, 1, 5.0, T0));

		ReviewerWeightResult result = calculator.calculate(reviews, Map.of());

		double mu = result.globalAverage().doubleValue();
		double shrunk = stat(result, 11).getShrunkAvg().doubleValue();
		assertThat(Math.abs(shrunk - mu)).isLessThan(Math.abs(5.0 - mu));
		assertThat(shrunk).isGreaterThan(mu).isLessThan(5.0);
	}

	@Test
	@DisplayName("AC-006-02·03·05: 계수 범위, 가중치 상한, 보정 별점 범위, 분포 합이 지켜진다")
	void rangesHold() {
		Random random = new Random(42);
		List<ReviewScoreInputRow> reviews = new ArrayList<>();
		Map<Long, Integer> followers = new HashMap<>();
		for (long m = 1; m <= 60; m++) {
			followers.put(m, random.nextInt(500));
			int count = 1 + random.nextInt(25);
			for (int i = 0; i < count; i++) {
				double rating = (10 + random.nextInt(41)) / 10.0;
				reviews.add(review(m, 1 + random.nextInt(40), 1 + random.nextInt(3), rating,
					T0.plusHours(random.nextInt(24 * 20))));
			}
		}
		// 같은 회원이 같은 가게를 두 번 쓰는 일은 DB 제약상 없으므로 (회원, 가게) 중복 제거
		Map<String, ReviewScoreInputRow> unique = new HashMap<>();
		reviews.forEach(r -> unique.put(r.getMemberId() + ":" + r.getStoreId(), r));

		ReviewerWeightResult result = calculator.calculate(new ArrayList<>(unique.values()), followers);

		for (ReviewerStatUpsertRow s : result.stats()) {
			assertThat(s.getFollowerFactor().doubleValue()).isBetween(1.0, 1.2);
			assertThat(s.getAgreement().doubleValue()).isBetween(0.8, 1.1);
			assertThat(s.getDiscrimination().doubleValue()).isBetween(0.2, 1.0);
			assertThat(distSum(s.getRatingDist())).isEqualTo(s.getReviewCount());
		}
		for (ReviewerExpertiseUpsertRow e : result.expertise()) {
			assertThat(e.getWeight().doubleValue()).isBetween(0.5, 3.0);
		}
		for (ReviewWeightUpsertRow w : result.weights()) {
			assertThat(w.getWeight().doubleValue()).isLessThanOrEqualTo(4.0);
			assertThat(w.getAdjustedRating().doubleValue()).isBetween(1.0, 5.0);
			assertThat(w.getWeight().scale()).isEqualTo(3);
		}
	}

	private int distSum(String json) {
		Matcher matcher = Pattern.compile("\":(\\d+)").matcher(json);
		int sum = 0;
		while (matcher.find()) {
			sum += Integer.parseInt(matcher.group(1));
		}
		return sum;
	}

	@Test
	@DisplayName("별점 분포는 0.5점 단위 8구간이고 5.0 은 마지막 구간이다")
	void ratingDistBuckets() {
		List<ReviewScoreInputRow> reviews = List.of(review(1, 1, 1, 1.0, T0), review(1, 2, 1, 1.4, T0),
			review(1, 3, 1, 1.5, T0), review(1, 4, 1, 4.4, T0), review(1, 5, 1, 4.5, T0), review(1, 6, 1, 5.0, T0));

		String dist = stat(calculator.calculate(reviews, Map.of()), 1).getRatingDist();

		assertThat(dist).isEqualTo("{\"1.0-1.4\":2,\"1.5-1.9\":1,\"2.0-2.4\":0,\"2.5-2.9\":0,\"3.0-3.4\":0,"
			+ "\"3.5-3.9\":0,\"4.0-4.4\":1,\"4.5-5.0\":2}");
	}

	@Test
	@DisplayName("AC-006-07: 별점 5.0만 20건 쓴 리뷰어의 변별력은 0.31 이하이고 같은 경험의 일반 리뷰어보다 가중치가 낮다")
	void alwaysFiveHasLowDiscrimination() {
		List<ReviewScoreInputRow> reviews = new ArrayList<>();
		Random random = new Random(7);
		for (long store = 1; store <= 20; store++) {
			reviews.add(review(1, store, 1, 5.0, T0));
			reviews.add(review(2, store, 1, (20 + random.nextInt(31)) / 10.0, T0));
		}

		ReviewerWeightResult result = calculator.calculate(reviews, Map.of());

		assertThat(stat(result, 1).getDiscrimination().doubleValue()).isLessThanOrEqualTo(0.31);
		assertThat(stat(result, 2).getDiscrimination().doubleValue()).isGreaterThan(0.6);
		Map<Long, ReviewWeightUpsertRow> byId = weightsById(result);
		double fiveStarAvgWeight = reviews.stream().filter(r -> r.getMemberId() == 1)
			.mapToDouble(r -> byId.get(r.getReviewId()).getWeight().doubleValue()).average().orElseThrow();
		double normalAvgWeight = reviews.stream().filter(r -> r.getMemberId() == 2)
			.mapToDouble(r -> byId.get(r.getReviewId()).getWeight().doubleValue()).average().orElseThrow();
		assertThat(fiveStarAvgWeight).isLessThan(normalAvgWeight);
	}

	@Test
	@DisplayName("AC-006-08: 같은 가게에 3일 안에 고득점 신규 리뷰 20건이 몰려도 몰림 감쇠 합은 4건 분량을 넘지 않는다")
	void burstIsDamped() {
		List<ReviewScoreInputRow> reviews = new ArrayList<>();
		for (long m = 1; m <= 20; m++) {
			reviews.add(review(m, 1, 1, 5.0, T0.plusHours(m)));
		}

		ReviewerWeightResult result = calculator.calculate(reviews, Map.of());

		double burstSum = result.weights().stream().mapToDouble(w -> w.getBurstFactor().doubleValue()).sum();
		assertThat(burstSum).isLessThanOrEqualTo(4.0);
		// m = 19 → B = 1 / (1 + 0.25 × (19 - 2))
		result.weights().forEach(w -> assertThat(w.getBurstFactor().doubleValue()).isCloseTo(1 / 5.25, within(0.001)));
	}

	@Test
	@DisplayName("몰림이 3일 밖이거나 2건 이하이면 감쇠하지 않는다")
	void burstNotAppliedOutsideWindowOrUnderFreeCount() {
		List<ReviewScoreInputRow> reviews = new ArrayList<>();
		reviews.add(review(1, 1, 1, 5.0, T0));
		reviews.add(review(2, 1, 1, 5.0, T0.plusDays(10)));
		reviews.add(review(3, 1, 1, 5.0, T0.plusDays(20)));
		reviews.add(review(4, 2, 1, 5.0, T0));
		reviews.add(review(5, 2, 1, 5.0, T0.plusHours(1)));
		reviews.add(review(6, 2, 1, 5.0, T0.plusHours(2)));

		ReviewerWeightResult result = calculator.calculate(reviews, Map.of());

		// 가게 2 는 서로 다른 둘이 같은 창에 있어 m = 2 → max(0, m - 2) = 0 → B = 1.0
		result.weights().forEach(w -> assertThat(w.getBurstFactor()).isEqualByComparingTo(BigDecimal.ONE));
	}

	@Test
	@DisplayName("AC-006-09: 리뷰가 적은 리뷰어는 팔로워가 많아도 팔로워 보정이 1.0에 가깝다")
	void followerFactorStaysLowWithFewReviews() {
		List<ReviewScoreInputRow> reviews = List.of(review(1, 1, 1, 4.0, T0), review(2, 2, 1, 4.0, T0));

		ReviewerWeightResult result = calculator.calculate(reviews, Map.of(1L, 100000));

		assertThat(stat(result, 1).getFollowerFactor().doubleValue()).isLessThan(1.03);
		assertThat(stat(result, 2).getFollowerFactor()).isEqualByComparingTo(BigDecimal.ONE);
		assertThat(stat(result, 1).getFollowerCount()).isEqualTo(100000);
	}

	@Test
	@DisplayName("리뷰도 많고 팔로워도 많으면 팔로워 보정이 1.2에 가까워진다")
	void followerFactorGrowsWithReviewsAndFollowers() {
		List<ReviewScoreInputRow> reviews = new ArrayList<>();
		for (long store = 1; store <= 200; store++) {
			reviews.add(review(1, store, 1, 3.0 + (store % 3), T0));
		}

		double factor = stat(calculator.calculate(reviews, Map.of(1L, 100)), 1).getFollowerFactor().doubleValue();

		assertThat(factor).isGreaterThan(1.15).isLessThanOrEqualTo(1.2);
	}

	@Test
	@DisplayName("AC-006-10: 비교 가능한 리뷰가 5건 미만인 리뷰어는 합의 일치가 1.0이다")
	void agreementIsOneWithFewComparable() {
		List<ReviewScoreInputRow> reviews = new ArrayList<>();
		for (long store = 1; store <= 3; store++) {
			for (long m = 1; m <= 6; m++) {
				reviews.add(review(m, store, 1, 2.0 + m * 0.5, T0));
			}
		}

		ReviewerWeightResult result = calculator.calculate(reviews, Map.of());

		result.stats().forEach(s -> {
			assertThat(s.getComparableCount()).isLessThan(5);
			assertThat(s.getAgreement()).isEqualByComparingTo(BigDecimal.ONE);
		});
	}

	@Test
	@DisplayName("같은 가게 다른 사람보다 늘 후하게 주는 리뷰어는 성향이 +이고 보정 별점이 낮아진다")
	void generousReviewerIsCorrected() {
		List<ReviewScoreInputRow> reviews = new ArrayList<>();
		Map<Long, Double> generousRating = new HashMap<>();
		long other = 100;
		for (long store = 1; store <= 5; store++) {
			reviews.add(review(1, store, 1, 4.0, T0));
			for (int i = 0; i < 5; i++) {
				reviews.add(review(other++, store, 1, 3.0, T0));
			}
		}

		ReviewerWeightResult result = calculator.calculate(reviews, Map.of());

		ReviewerStatUpsertRow generous = stat(result, 1);
		assertThat(generous.getComparableCount()).isEqualTo(5);
		assertThat(generous.getBiasOffset().doubleValue()).isPositive();
		Map<Long, ReviewWeightUpsertRow> byId = weightsById(result);
		reviews.stream().filter(r -> r.getMemberId() == 1)
			.forEach(r -> assertThat(byId.get(r.getReviewId()).getAdjustedRating().doubleValue()).isLessThan(4.0));
	}

	@Test
	@DisplayName("몰림 감쇠가 걸린 리뷰는 성향·합의 비교에서 제외된다")
	void burstReviewsAreExcludedFromComparison() {
		List<ReviewScoreInputRow> reviews = new ArrayList<>();
		for (long m = 1; m <= 10; m++) {
			reviews.add(review(m, 1, 1, 5.0, T0.plusHours(m)));
		}

		ReviewerWeightResult result = calculator.calculate(reviews, Map.of());

		result.stats().forEach(s -> assertThat(s.getComparableCount()).isZero());
	}

	@Test
	@DisplayName("분야별 리뷰가 많을수록 전문도가 커지고 리뷰 1건이면 최소값이다")
	void expertiseGrowsWithReviewCount() {
		List<ReviewScoreInputRow> reviews = new ArrayList<>();
		Random random = new Random(1);
		for (long store = 1; store <= 30; store++) {
			reviews.add(review(1, store, 1, (10 + random.nextInt(41)) / 10.0, T0));
		}
		reviews.add(review(1, 100, 2, 3.0, T0));
		for (long store = 1; store <= 30; store++) {
			reviews.add(review(2, store, 1, (10 + random.nextInt(41)) / 10.0, T0));
		}

		ReviewerWeightResult result = calculator.calculate(reviews, Map.of());

		double many = expertise(result, 1, 1);
		double single = expertise(result, 1, 2);
		assertThat(single).isEqualTo(0.5);
		assertThat(many).isGreaterThan(single).isLessThanOrEqualTo(3.0);
	}

	private double expertise(ReviewerWeightResult result, long member, int category) {
		return result.expertise().stream()
			.filter(e -> e.getMemberId() == member && e.getCategoryId() == category)
			.findFirst().orElseThrow().getWeight().doubleValue();
	}
}
